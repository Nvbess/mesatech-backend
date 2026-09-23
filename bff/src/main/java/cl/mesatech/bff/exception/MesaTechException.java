package cl.mesatech.bff.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Error controlado: lleva el código de {@link CodigosError} que verá el usuario y el status HTTP.
 * El detalle técnico va en {@code detalle} y solo se registra en el log.
 */
@Getter
public class MesaTechException extends RuntimeException {

    private final HttpStatus status;
    private final String codigoError;

    public MesaTechException(HttpStatus status, String codigoError, String detalle) {
        super(detalle);
        this.status = status;
        this.codigoError = codigoError;
    }

    public MesaTechException(HttpStatus status, String codigoError) {
        this(status, codigoError, codigoError);
    }
}
