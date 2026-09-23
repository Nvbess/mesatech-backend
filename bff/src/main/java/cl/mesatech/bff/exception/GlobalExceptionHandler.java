package cl.mesatech.bff.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MesaTechException.class)
    public ResponseEntity<RespuestaError> handleMesaTech(MesaTechException ex) {
        log.warn("[{}] {}", ex.getStatus().value(), ex.getMessage());
        return responder(ex.getStatus(), ex.getCodigoError());
    }

    // Los microservicios ya responden con el formato estándar: se reenvía tal cual.
    // Si la respuesta no trae código (error no controlado), no se expone su contenido.
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<?> handleDownstreamError(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (body.contains("\"codigo\"")) {
            return ResponseEntity.status(ex.getStatusCode())
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(body);
        }
        log.error("Respuesta no estándar del microservicio [{}]: {}", ex.getStatusCode().value(), body);
        return responder(HttpStatus.BAD_GATEWAY, CodigosError.ERRORINTERNO);
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<RespuestaError> handleServicioCaido(ResourceAccessException ex) {
        log.error("Microservicio no disponible: {}", ex.getMessage());
        return responder(HttpStatus.SERVICE_UNAVAILABLE, CodigosError.SERVICIONODISPONIBLE);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<RespuestaError> handleDatosInvalidos(Exception ex) {
        log.warn("Datos inválidos: {}", ex.getMessage());
        return responder(HttpStatus.BAD_REQUEST, CodigosError.DATOSINVALIDOS);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<RespuestaError> handleAccesoDenegado(AccessDeniedException ex) {
        return responder(HttpStatus.FORBIDDEN, CodigosError.SINPERMISOS);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespuestaError> handleInesperado(Exception ex) {
        log.error("Error no controlado", ex);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, CodigosError.ERRORINTERNO);
    }

    private ResponseEntity<RespuestaError> responder(HttpStatus status, String codigoError) {
        return ResponseEntity.status(status).body(RespuestaError.de(codigoError));
    }
}
