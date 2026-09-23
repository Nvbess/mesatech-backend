package cl.mesatech.ms_solicitudes.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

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
