package com.tufactuscan.sincronizacion;

import com.tufactuscan.sincronizacion.dto.CambiosResponse;
import com.tufactuscan.sincronizacion.dto.SubidaSyncRequest;
import com.tufactuscan.sincronizacion.dto.SubidaSyncResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

/**
 * Endpoints de sincronización de la app móvil (modo sin conexión).
 *
 * <ul>
 *   <li>{@code POST /api/sync/subir}: envía en lote lo creado, editado o borrado sin conexión.</li>
 *   <li>{@code GET /api/sync/cambios?desde=2026-12-07T09:00:00Z}: lo cambiado en el
 *       servidor desde esa fecha. Sin {@code desde}, devuelve todo (primera sincronización).</li>
 * </ul>
 *
 * <p>Uso: la app llama primero a subir y después a cambios, cada vez que
 * recupera la conexión. Todos los roles pueden sincronizar; los permisos de
 * cada documento se comprueban igual que con conexión.</p>
 */
@RestController
@RequestMapping("/api/sync")
public class SincronizacionController {

    private final SincronizacionService servicio;

    public SincronizacionController(SincronizacionService servicio) {
        this.servicio = servicio;
    }

    /** Sube los documentos pendientes del móvil. Siempre responde 200 con el resultado de cada uno. */
    @PostMapping("/subir")
    public SubidaSyncResponse subir(@Valid @RequestBody SubidaSyncRequest peticion) {
        return SubidaSyncResponse.de(servicio.subir(peticion.documentos()));
    }

    /** Cambios desde la fecha indicada (formato ISO-8601 en UTC, p. ej. 2026-12-07T09:00:00Z). */
    @GetMapping("/cambios")
    public CambiosResponse cambios(@RequestParam(required = false) Instant desde) {
        return servicio.cambios(desde);
    }
}
