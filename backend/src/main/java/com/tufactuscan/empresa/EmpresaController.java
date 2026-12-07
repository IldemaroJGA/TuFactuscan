package com.tufactuscan.empresa;

import com.tufactuscan.empresa.dto.CambioFiscalRequest;
import com.tufactuscan.empresa.dto.ContactoRequest;
import com.tufactuscan.empresa.dto.DatosFiscalesResponse;
import com.tufactuscan.empresa.dto.EmpresaResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints de los datos de la empresa ({@code /api/empresa}).
 *
 * <p>Uso: {@code @PreAuthorize("hasRole('ADMIN')")} en la clase protege todos
 * los métodos; un EMPLEADO recibe 403. La excepción es la consulta del
 * historial fiscal, que necesita cualquier usuario para que la app compruebe
 * las facturas. Siempre se trabaja con la empresa del token.</p>
 */
@RestController
@RequestMapping("/api/empresa")
@PreAuthorize("hasRole('ADMIN')")
public class EmpresaController {

    private final EmpresaService empresaService;

    public EmpresaController(EmpresaService empresaService) {
        this.empresaService = empresaService;
    }

    /** GET /api/empresa: datos vigentes, contacto e historial fiscal. */
    @GetMapping
    public EmpresaResponse consultar() {
        return empresaService.miEmpresa();
    }

    /** PUT /api/empresa/contacto: cambia nombre comercial, correo y teléfono. */
    @PutMapping("/contacto")
    public EmpresaResponse cambiarContacto(@Valid @RequestBody ContactoRequest datos) {
        return empresaService.cambiarContacto(datos);
    }

    /** POST /api/empresa/datos-fiscales: trámite protegido; crea una versión nueva (201 Created). */
    @PostMapping("/datos-fiscales")
    @ResponseStatus(HttpStatus.CREATED)
    public EmpresaResponse cambiarDatosFiscales(@Valid @RequestBody CambioFiscalRequest datos) {
        return empresaService.cambiarDatosFiscales(datos);
    }

    /** GET /api/empresa/datos-fiscales: historial fiscal. Cualquier usuario autenticado. */
    @GetMapping("/datos-fiscales")
    @PreAuthorize("isAuthenticated()")
    public List<DatosFiscalesResponse> historial() {
        return empresaService.miHistorial();
    }
}
