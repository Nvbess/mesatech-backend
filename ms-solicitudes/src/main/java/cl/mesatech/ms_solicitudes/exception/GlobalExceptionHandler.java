package cl.mesatech.ms_solicitudes.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MesaTechException.class)
    public ResponseEntity<RespuestaError> handleMesaTech(MesaTechException ex) {
        log.warn("[{}] {}", ex.getStatus().value(), ex.getMessage());
        return responder(ex.getStatus(), ex.getCodigoError());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            DataIntegrityViolationException.class})
    public ResponseEntity<RespuestaError> handleDatosInvalidos(Exception ex) {
        log.warn("Datos inválidos: {}", ex.getMessage());
        return responder(HttpStatus.BAD_REQUEST, CodigosError.DATOSINVALIDOS);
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
