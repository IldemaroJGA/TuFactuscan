package com.tufactuscan.documento;

import com.tufactuscan.comun.error.ConflictoException;
import com.tufactuscan.comun.error.DatosInvalidosException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.documento.dto.DocumentoDetalle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Objects;

/**
 * Guarda, entrega y borra los ficheros (imágenes escaneadas y PDF) de los documentos.
 *
 * <p>Uso: lo llama {@link FicheroController}. Los ficheros van a disco, en
 * {@code <carpeta>/empresa-<id>/<año>/<mes>/<uuid>-p<página>.<ext>}; en la
 * base de datos solo se guardan la ruta y los metadatos.</p>
 *
 * <p>Reglas:</p>
 * <ul>
 *   <li>Solo JPEG, PNG o PDF. El tipo se comprueba por los primeros bytes del
 *       contenido («firma» del fichero), no por la extensión, que es fácil de falsear.</li>
 *   <li>Máximo 10 MB por fichero (spring.servlet.multipart.max-file-size).</li>
 *   <li>Un documento tiene o varias páginas escaneadas o un único PDF, y como
 *       mucho {@value #MAX_PAGINAS} ficheros.</li>
 *   <li>Mismos permisos que el documento: el EMPLEADO solo en los suyos; todo
 *       filtrado por empresa (un fichero de otra empresa responde 404).</li>
 * </ul>
 */
@Service
public class FicheroService {

    private static final Logger log = LoggerFactory.getLogger(FicheroService.class);

    /** Máximo de ficheros por documento. */
    static final int MAX_PAGINAS = 10;

    /** Firmas (primeros bytes) de los formatos admitidos. */
    private static final byte[] FIRMA_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] FIRMA_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] FIRMA_PDF = {'%', 'P', 'D', 'F', '-'};

    private final DocumentoRepository documentos;
    private final ImagenDocumentoRepository ficheros;
    private final Path carpetaRaiz;

    public FicheroService(DocumentoRepository documentos, ImagenDocumentoRepository ficheros,
                          @Value("${tufactuscan.ficheros.carpeta}") String carpeta) {
        this.documentos = documentos;
        this.ficheros = ficheros;
        this.carpetaRaiz = Path.of(carpeta).toAbsolutePath().normalize();
    }

    /**
     * Guarda un fichero como nueva página del documento.
     *
     * @return los datos del fichero guardado (id, página, tipo, tamaño)
     * @throws DatosInvalidosException 400 si está vacío o no es JPEG, PNG o PDF
     * @throws ConflictoException      409 si rompe la regla de páginas/PDF
     */
    @Transactional
    public DocumentoDetalle.Fichero subir(Long documentoId, MultipartFile fichero) {
        UsuarioActual actual = UsuarioActual.obtener();
        Documento doc = documentos.findByIdAndEmpresaIdAndEliminadoFalse(documentoId, actual.empresaId())
                .orElseThrow(() -> new NoEncontradoException("Documento no encontrado"));
        comprobarPuedeModificar(doc, actual);

        if (fichero == null || fichero.isEmpty()) {
            throw new DatosInvalidosException("fichero", "El fichero está vacío");
        }
        Formato formato = detectarFormato(fichero);
        comprobarReglasDePaginas(doc, formato);

        short pagina = (short) (doc.getImagenes().stream().mapToInt(ImagenDocumento::getPagina).max().orElse(0) + 1);
        LocalDate hoy = LocalDate.now();
        String rutaRelativa = "empresa-%d/%d/%02d/%s-p%d.%s".formatted(
                actual.empresaId(), hoy.getYear(), hoy.getMonthValue(), doc.getUuid(), pagina, formato.extension);
        Path destino = resolver(rutaRelativa);

        try (InputStream entrada = fichero.getInputStream()) {
            Files.createDirectories(destino.getParent());
            Files.copy(entrada, destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("No se ha podido guardar el fichero", e);
        }

        try {
            ImagenDocumento imagen = new ImagenDocumento(pagina, rutaRelativa, formato.mime, fichero.getSize());
            doc.addImagen(imagen);
            doc.marcarModificado();
            ficheros.saveAndFlush(imagen);
            return aDto(imagen);
        } catch (RuntimeException e) {
            // Si falla la base de datos, no se deja un fichero huérfano en disco
            borrarDeDisco(rutaRelativa);
            throw e;
        }
    }

    /** Devuelve el fichero para descargarlo. 404 si no existe o es de otra empresa. */
    @Transactional(readOnly = true)
    public FicheroDescarga descargar(Long ficheroId) {
        UsuarioActual actual = UsuarioActual.obtener();
        ImagenDocumento imagen = buscar(ficheroId, actual.empresaId());
        Path ruta = resolver(imagen.getRutaFichero());
        if (!Files.isRegularFile(ruta)) {
            log.warn("Falta en disco el fichero {} ({})", imagen.getId(), imagen.getRutaFichero());
            throw new NoEncontradoException("El fichero no está disponible");
        }
        String nombre = "documento-%d-p%d.%s".formatted(imagen.getDocumento().getId(), imagen.getPagina(),
                Formato.desdeMime(imagen.getTipoMime()).extension);
        return new FicheroDescarga(new PathResource(ruta), imagen.getTipoMime(), nombre);
    }

    /** Borra un fichero del documento (y de disco). */
    @Transactional
    public void borrar(Long ficheroId) {
        UsuarioActual actual = UsuarioActual.obtener();
        ImagenDocumento imagen = buscar(ficheroId, actual.empresaId());
        Documento doc = imagen.getDocumento();
        comprobarPuedeModificar(doc, actual);

        doc.getImagenes().remove(imagen);   // orphanRemoval borra la fila
        doc.marcarModificado();
        borrarDeDisco(imagen.getRutaFichero());
    }

    // ----- Métodos auxiliares -----

    private ImagenDocumento buscar(Long id, Long empresaId) {
        return ficheros.findByIdAndDocumentoEmpresaIdAndDocumentoEliminadoFalse(id, empresaId)
                .orElseThrow(() -> new NoEncontradoException("Fichero no encontrado"));
    }

    /** Misma regla que DocumentoService: el EMPLEADO solo modifica lo que escaneó él. */
    private void comprobarPuedeModificar(Documento doc, UsuarioActual actual) {
        if (actual.esAdmin()) {
            return;
        }
        boolean esSuyo = doc.getUsuario() != null && Objects.equals(doc.getUsuario().getId(), actual.id());
        if (!esSuyo) {
            throw new AccessDeniedException("Solo puedes modificar los documentos que has escaneado tú");
        }
    }

    /** O varias imágenes o un único PDF, y como mucho MAX_PAGINAS ficheros. */
    private void comprobarReglasDePaginas(Documento doc, Formato nuevo) {
        var actuales = doc.getImagenes();
        if (actuales.size() >= MAX_PAGINAS) {
            throw new ConflictoException("El documento ya tiene el máximo de " + MAX_PAGINAS + " ficheros");
        }
        boolean tienePdf = actuales.stream().anyMatch(ImagenDocumento::esPdf);
        if (tienePdf) {
            throw new ConflictoException("El documento ya tiene un PDF: bórralo antes de subir otro fichero");
        }
        if (nuevo == Formato.PDF && !actuales.isEmpty()) {
            throw new ConflictoException("El documento ya tiene páginas escaneadas: un PDF debe ir solo");
        }
    }

    /** Lee los primeros bytes y decide el formato real del fichero. */
    private Formato detectarFormato(MultipartFile fichero) {
        byte[] cabecera;
        try (InputStream entrada = fichero.getInputStream()) {
            cabecera = entrada.readNBytes(8);
        } catch (IOException e) {
            throw new UncheckedIOException("No se ha podido leer el fichero", e);
        }
        if (empiezaPor(cabecera, FIRMA_JPEG)) return Formato.JPEG;
        if (empiezaPor(cabecera, FIRMA_PNG)) return Formato.PNG;
        if (empiezaPor(cabecera, FIRMA_PDF)) return Formato.PDF;
        throw new DatosInvalidosException("fichero", "Solo se admiten imágenes JPEG o PNG y documentos PDF");
    }

    private static boolean empiezaPor(byte[] datos, byte[] firma) {
        return datos.length >= firma.length && Arrays.equals(Arrays.copyOf(datos, firma.length), firma);
    }

    /**
     * Convierte una ruta relativa en absoluta y comprueba que queda dentro de
     * la carpeta de ficheros (evita rutas como "../../etc/passwd").
     */
    private Path resolver(String rutaRelativa) {
        Path ruta = carpetaRaiz.resolve(rutaRelativa).normalize();
        if (!ruta.startsWith(carpetaRaiz)) {
            throw new IllegalStateException("Ruta de fichero no permitida: " + rutaRelativa);
        }
        return ruta;
    }

    private void borrarDeDisco(String rutaRelativa) {
        try {
            Files.deleteIfExists(resolver(rutaRelativa));
        } catch (IOException e) {
            log.warn("No se ha podido borrar el fichero {}", rutaRelativa, e);
        }
    }

    private static DocumentoDetalle.Fichero aDto(ImagenDocumento i) {
        return new DocumentoDetalle.Fichero(i.getId(), i.getPagina(), i.getTipoMime(), i.getTamanoBytes(), i.esPdf());
    }

    /** Formatos admitidos con su tipo MIME y extensión. */
    enum Formato {
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        PDF(ImagenDocumento.MIME_PDF, "pdf");

        final String mime;
        final String extension;

        Formato(String mime, String extension) {
            this.mime = mime;
            this.extension = extension;
        }

        static Formato desdeMime(String mime) {
            for (Formato f : values()) {
                if (f.mime.equals(mime)) return f;
            }
            return JPEG;
        }
    }

    /** Lo que necesita el controlador para enviar el fichero. */
    public record FicheroDescarga(Resource recurso, String tipoMime, String nombre) {
    }
}
