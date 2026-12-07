package com.tufactuscan.empresa;

import com.tufactuscan.comun.error.DatosInvalidosException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.RegistroSeguridad;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.empresa.dto.CambioFiscalRequest;
import com.tufactuscan.empresa.dto.ContactoRequest;
import com.tufactuscan.empresa.dto.DatosFiscalesResponse;
import com.tufactuscan.empresa.dto.EmpresaResponse;
import com.tufactuscan.usuario.Usuario;
import com.tufactuscan.usuario.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lógica de los datos de la empresa: consulta, contacto e historial fiscal.
 *
 * <p>Uso: lo llama {@link EmpresaController}; {@code AuthService} lo usa para
 * crear la versión 1 en el registro y para tener los datos vigentes al día.</p>
 *
 * <p>Dos niveles de protección:</p>
 * <ul>
 *   <li><b>Contacto</b> (nombre comercial, correo, teléfono): se cambia directamente.</li>
 *   <li><b>Datos fiscales</b> (razón social, forma jurídica, domicilio fiscal):
 *       solo con el trámite protegido, que crea una versión nueva del historial
 *       con motivo, fecha «válido desde», contraseña y confirmación.</li>
 * </ul>
 * <p>El NIF no se puede cambiar: si cambia, es otra empresa.</p>
 */
@Service
public class EmpresaService {

    /** Motivo de la primera versión del historial. */
    public static final String MOTIVO_ALTA = "Alta de la empresa";

    /** Como mucho, un cambio se puede programar con un año de antelación. */
    private static final int MAX_DIAS_FUTURO = 365;

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmpresaRepository empresas;
    private final EmpresaDatosFiscalesRepository versiones;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final RegistroSeguridad registro;

    public EmpresaService(EmpresaRepository empresas, EmpresaDatosFiscalesRepository versiones,
                          UsuarioRepository usuarios, PasswordEncoder passwordEncoder,
                          RegistroSeguridad registro) {
        this.empresas = empresas;
        this.versiones = versiones;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.registro = registro;
    }

    // ----- Consultas -----

    /** Datos de la empresa del usuario con su historial fiscal (GET /api/empresa). */
    @Transactional
    public EmpresaResponse miEmpresa() {
        Empresa empresa = cargarMiEmpresa();
        List<EmpresaDatosFiscales> historial = historialDe(empresa);
        return EmpresaResponse.desde(empresa, historial);
    }

    /**
     * Historial fiscal de la empresa del usuario (GET /api/empresa/datos-fiscales).
     * Lo usan todos los usuarios: la app lo necesita para comprobar las facturas.
     */
    @Transactional
    public List<DatosFiscalesResponse> miHistorial() {
        return historialDe(cargarMiEmpresa()).stream().map(DatosFiscalesResponse::desde).toList();
    }

    // ----- Cambios -----

    /** Cambia los datos de contacto (PUT /api/empresa/contacto). */
    @Transactional
    public EmpresaResponse cambiarContacto(ContactoRequest datos) {
        Empresa empresa = cargarMiEmpresa();
        empresa.setNombreComercial(textoOpcional(datos.nombreComercial()));
        empresa.setEmail(datos.email().trim().toLowerCase(Locale.ROOT));
        empresa.setTelefono(datos.telefono().trim());
        registro.cambioContactoEmpresa(empresa.getId());
        return EmpresaResponse.desde(empresa, historialDe(empresa));
    }

    /**
     * Cambia los datos fiscales creando una versión nueva del historial
     * (POST /api/empresa/datos-fiscales).
     *
     * <p>Reglas de negocio:</p>
     * <ul>
     *   <li>La contraseña del administrador debe ser correcta.</li>
     *   <li>La fecha «válido desde» debe ser posterior a la de la última versión
     *       (no se reescribe el pasado ya registrado) y como mucho un año en el futuro.</li>
     *   <li>Un autónomo no puede pasar a sociedad ni al revés: cambia el NIF y es
     *       otra empresa. Entre S.L. y S.A. sí (transformación: se conserva el NIF).</li>
     *   <li>Los datos deben cambiar algo respecto a la última versión.</li>
     * </ul>
     * <p>Si la fecha ya ha llegado, los datos nuevos pasan a ser los vigentes al momento.</p>
     *
     * @throws DatosInvalidosException 400 con el campo que falla
     */
    @Transactional
    public EmpresaResponse cambiarDatosFiscales(CambioFiscalRequest datos) {
        UsuarioActual actual = UsuarioActual.obtener();
        Empresa empresa = cargarMiEmpresa();
        Usuario usuario = usuarios.findById(actual.id())
                .orElseThrow(() -> new NoEncontradoException("Usuario no encontrado"));

        if (!passwordEncoder.matches(datos.password(), usuario.getPasswordHash())) {
            registro.cambioFiscalRechazado(empresa.getId());
            throw new DatosInvalidosException("password", "La contraseña no es correcta");
        }

        List<EmpresaDatosFiscales> historial = historialDe(empresa);
        EmpresaDatosFiscales ultima = historial.get(0);
        comprobarFecha(datos.validoDesde(), ultima.getValidoDesde());
        comprobarFormaJuridica(empresa, ultima.getFormaJuridica(), datos.formaJuridica());

        EmpresaDatosFiscales nueva = new EmpresaDatosFiscales(empresa,
                datos.razonSocial().trim(), datos.formaJuridica(), datos.direccion().trim(),
                datos.codigoPostal().trim(), datos.municipio().trim(), datos.provincia().trim(),
                datos.validoDesde(), datos.motivo().trim(), usuario);
        if (nueva.mismosDatosQue(ultima)) {
            throw new DatosInvalidosException("datos", "Los datos son iguales a los vigentes: no hay nada que cambiar");
        }
        versiones.save(nueva);
        registro.cambioDatosFiscales(empresa.getId(), nueva.getId(), nueva.getValidoDesde());

        List<EmpresaDatosFiscales> nuevoHistorial = new ArrayList<>(historial);
        nuevoHistorial.add(0, nueva);
        aplicarVigente(empresa, nuevoHistorial);
        return EmpresaResponse.desde(empresa, nuevoHistorial);
    }

    // ----- Usado por AuthService -----

    /** Crea la versión 1 del historial al registrar una empresa nueva. */
    @Transactional
    public void crearVersionInicial(Empresa empresa, Usuario admin) {
        versiones.save(EmpresaDatosFiscales.copiaDe(empresa, LocalDate.now(), MOTIVO_ALTA, admin));
    }

    /**
     * Pone al día los datos vigentes de la empresa: si un cambio programado con
     * fecha futura ya ha llegado, lo copia a la tabla {@code empresa}. Se llama
     * al iniciar sesión y en {@code /api/auth/me}, así los datos que recibe la
     * app siempre son los vigentes sin necesidad de un proceso programado.
     */
    @Transactional
    public void ponerAlDia(Empresa empresa) {
        historialDe(empresa);
    }

    // ------------------------------------------------------------------

    /**
     * Historial de la empresa (más reciente primero). Si la empresa no tiene
     * ninguna versión (empresas de los datos de prueba o anteriores al cambio),
     * crea la versión 1 con sus datos actuales. Además aplica la versión vigente.
     */
    private List<EmpresaDatosFiscales> historialDe(Empresa empresa) {
        List<EmpresaDatosFiscales> historial = versiones.findByEmpresaIdOrderByValidoDesdeDesc(empresa.getId());
        if (historial.isEmpty()) {
            LocalDate alta = empresa.getCreadoEn() != null ? empresa.getCreadoEn().toLocalDate() : LocalDate.now();
            historial = List.of(versiones.save(EmpresaDatosFiscales.copiaDe(empresa, alta, MOTIVO_ALTA, null)));
        }
        aplicarVigente(empresa, historial);
        return historial;
    }

    /** Copia a la empresa la versión vigente hoy (la más reciente cuya fecha ya ha llegado). */
    private static void aplicarVigente(Empresa empresa, List<EmpresaDatosFiscales> historial) {
        LocalDate hoy = LocalDate.now();
        historial.stream()
                .filter(v -> !v.getValidoDesde().isAfter(hoy))
                .findFirst()
                .filter(v -> !v.coincideCon(empresa))
                .ifPresent(v -> v.aplicarA(empresa));   // se guarda al terminar la transacción
    }

    /** La fecha debe ser posterior a la última versión y no más de un año en el futuro. */
    private static void comprobarFecha(LocalDate validoDesde, LocalDate ultima) {
        if (!validoDesde.isAfter(ultima)) {
            throw new DatosInvalidosException("validoDesde",
                    "La fecha debe ser posterior al " + ultima.format(FECHA) + ", la del último cambio registrado");
        }
        if (validoDesde.isAfter(LocalDate.now().plusDays(MAX_DIAS_FUTURO))) {
            throw new DatosInvalidosException("validoDesde", "La fecha no puede ser de dentro de más de un año");
        }
    }

    /**
     * Autónomo ↔ sociedad no se permite (otra persona fiscal, otro NIF).
     * Si la empresa aún no tenía tipo (empresas anteriores), el nuevo debe
     * corresponder a su NIF.
     */
    private static void comprobarFormaJuridica(Empresa empresa, FormaJuridica actual, FormaJuridica nueva) {
        if (actual == null) {
            if (!nueva.identificadorValido(empresa.getNif())) {
                throw new DatosInvalidosException("formaJuridica",
                        "El tipo de empresa no corresponde al NIF " + empresa.getNif());
            }
            return;
        }
        boolean eraAutonomo = actual == FormaJuridica.AUTONOMO;
        boolean seraAutonomo = nueva == FormaJuridica.AUTONOMO;
        if (eraAutonomo != seraAutonomo) {
            throw new DatosInvalidosException("formaJuridica",
                    "Un autónomo no puede pasar a ser sociedad ni al revés: cambia el NIF y es otra empresa. "
                            + "Registra la nueva empresa en TuFactuScan");
        }
    }

    /** Empresa del usuario de la petición (sale del token, nunca del cliente). */
    private Empresa cargarMiEmpresa() {
        Long empresaId = UsuarioActual.obtener().empresaId();
        return empresas.findById(empresaId)
                .orElseThrow(() -> new NoEncontradoException("Empresa no encontrada"));
    }

    /** Texto opcional: null si viene vacío, o sin espacios a los lados. */
    private static String textoOpcional(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
