package com.tufactuscan.comun.error;

import com.tufactuscan.comun.seguridad.RegistroSeguridad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manejador global de errores de la API.
 *
 * <p>Uso: atrapa las excepciones que salen de cualquier controlador y las
 * convierte en un {@link ApiError} con el código HTTP adecuado. Así los
 * controladores solo lanzan excepciones y nunca se devuelven trazas de Java
 * ni detalles internos al cliente.</p>
 */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);

    /** Para anotar los accesos sin permiso (403) en el registro de seguridad. */
    private final RegistroSeguridad registro;

    public ManejadorErrores(RegistroSeguridad registro) {
        this.registro = registro;
    }

    /** 400: algún campo no cumple las validaciones (@NotBlank, @Email...). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validacion(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> campos.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ApiError error = new ApiError(400, "VALIDACION", "Revisa los datos enviados", campos);
        return ResponseEntity.badRequest().body(error);
    }

    /** 400: una regla de negocio sobre un campo (p. ej. NIF con letra de control incorrecta). */
    @ExceptionHandler(DatosInvalidosException.class)
    public ResponseEntity<ApiError> datosInvalidos(DatosInvalidosException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put(ex.getCampo(), ex.getMessage());
        return ResponseEntity.badRequest().body(new ApiError(400, "VALIDACION", ex.getMessage(), campos));
    }

    /** 400: el cuerpo de la petición no es un JSON válido o tiene tipos incorrectos. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> jsonIncorrecto(HttpMessageNotReadableException ex) {
        return responder(HttpStatus.BAD_REQUEST, "PETICION_INCORRECTA", "El formato de los datos no es válido");
    }

    /** 400: un parámetro de la URL no se puede convertir (p. ej. tipo=XYZ o fecha mal escrita). */
    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> parametroIncorrecto(Exception ex) {
        return responder(HttpStatus.BAD_REQUEST, "PARAMETRO_INCORRECTO",
                "Algún parámetro de la petición no es válido");
    }

    /** 400: falta el fichero en una subida multipart, o la petición no es multipart. */
    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<ApiError> subidaIncorrecta(Exception ex) {
        // MaxUploadSizeExceededException también es una MultipartException, pero Spring
        // elige siempre el manejador más concreto (el de 413, justo debajo).
        return responder(HttpStatus.BAD_REQUEST, "PETICION_INCORRECTA",
                "Falta el fichero: envíalo como multipart/form-data en el campo «fichero»");
    }

    /** 413: el fichero supera el tamaño máximo (10 MB). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> ficheroDemasiadoGrande(MaxUploadSizeExceededException ex) {
        return responder(HttpStatus.CONTENT_TOO_LARGE, "FICHERO_DEMASIADO_GRANDE",
                "El fichero supera el tamaño máximo permitido (10 MB)");
    }

    /** 415: el cuerpo no tiene el formato que espera la ruta (p. ej. una subida que no es multipart). */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> formatoNoSoportado(HttpMediaTypeNotSupportedException ex) {
        return responder(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FORMATO_NO_SOPORTADO",
                "El formato de la petición no es el esperado por esta ruta");
    }

    /** 401: login fallido. */
    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<ApiError> credenciales(CredencialesInvalidasException ex) {
        return responder(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS", ex.getMessage());
    }

    /** 403: el rol no permite la acción (lanzada por @PreAuthorize). */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> sinPermiso(AccessDeniedException ex) {
        registro.accesoDenegado();
        return responder(HttpStatus.FORBIDDEN, "SIN_PERMISO", "No tienes permiso para realizar esta acción");
    }

    /** 404: recurso inexistente o de otra empresa. */
    @ExceptionHandler(NoEncontradoException.class)
    public ResponseEntity<ApiError> noEncontrado(NoEncontradoException ex) {
        return responder(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", ex.getMessage());
    }

    /** 404: la ruta no existe (p. ej. /api/loquesea). */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> rutaInexistente(NoResourceFoundException ex) {
        return responder(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", "La ruta solicitada no existe");
    }

    /** 405: la ruta existe pero no admite ese método (p. ej. GET en vez de POST). */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> metodoNoPermitido(HttpRequestMethodNotSupportedException ex) {
        return responder(HttpStatus.METHOD_NOT_ALLOWED, "METODO_NO_PERMITIDO",
                "Método HTTP no permitido en esta ruta");
    }

    /** 409: conflicto con datos existentes o con una regla de negocio. */
    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<ApiError> conflicto(ConflictoException ex) {
        return responder(HttpStatus.CONFLICT, "CONFLICTO", ex.getMessage());
    }

    /** 500: cualquier error no previsto. Se registra en el log, pero al cliente solo se le da un mensaje genérico. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> inesperado(Exception ex) {
        // Ordenar por un campo que no existe (?sort=loquesea) lanza PropertyReferenceException.
        // Se reconoce por el nombre porque Spring Data 4 la cambió de paquete entre versiones.
        if ("PropertyReferenceException".equals(ex.getClass().getSimpleName())) {
            return responder(HttpStatus.BAD_REQUEST, "ORDEN_INCORRECTO",
                    "No se puede ordenar por ese campo");
        }
        log.error("Error no controlado", ex);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                "Se ha producido un error. Inténtalo de nuevo más tarde");
    }

    /** Construye la respuesta con el formato común. */
    private ResponseEntity<ApiError> responder(HttpStatus status, String codigo, String mensaje) {
        return ResponseEntity.status(status).body(ApiError.de(status.value(), codigo, mensaje));
    }
}
