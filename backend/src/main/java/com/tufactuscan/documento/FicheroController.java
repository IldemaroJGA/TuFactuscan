package com.tufactuscan.documento;

import com.tufactuscan.documento.dto.DocumentoDetalle;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints de los ficheros de un documento (páginas escaneadas o PDF).
 *
 * <ul>
 *   <li>{@code POST /api/documentos/{id}/ficheros}: sube un fichero
 *       ({@code multipart/form-data}, campo {@code fichero}). 201 Created.</li>
 *   <li>{@code GET /api/ficheros/{id}}: descarga el fichero.</li>
 *   <li>{@code DELETE /api/ficheros/{id}}: lo borra. 204 No Content.</li>
 * </ul>
 *
 * <p>Uso: la app sube primero los datos del documento y después sus
 * ficheros. La lógica y las reglas están en {@link FicheroService}.</p>
 */
@RestController
@RequestMapping("/api")
public class FicheroController {

    private final FicheroService servicio;

    public FicheroController(FicheroService servicio) {
        this.servicio = servicio;
    }

    /** Sube un fichero JPEG, PNG o PDF (máx. 10 MB) como nueva página del documento. */
    @PostMapping(path = "/documentos/{id}/ficheros", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDetalle.Fichero subir(@PathVariable Long id, @RequestParam("fichero") MultipartFile fichero) {
        return servicio.subir(id, fichero);
    }

    /** Descarga el fichero. "inline" permite verlo directamente en el navegador o en la app. */
    @GetMapping("/ficheros/{id}")
    public ResponseEntity<Resource> descargar(@PathVariable Long id) {
        FicheroService.FicheroDescarga f = servicio.descargar(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.tipoMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(f.nombre()).build().toString())
                .cacheControl(CacheControl.noStore().cachePrivate())   // son datos de la empresa: no guardarlos en cachés compartidas
                .body(f.recurso());
    }

    /** Borra un fichero del documento. */
    @DeleteMapping("/ficheros/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(@PathVariable Long id) {
        servicio.borrar(id);
    }
}
