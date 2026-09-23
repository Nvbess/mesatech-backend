package cl.mesatech.bff.exception;

/**
 * Códigos de error del BFF (seguridad e integración). Rango ERR-000 a ERR-099.
 * Formato: "EXITO;MENSAJE PARA EL USUARIO;CODIGO".
 */
public final class CodigosError {

    public static final String TOKENINVALIDO        = "FALSE;El token enviado no es válido.;ERR-000";
    public static final String SESIONEXPIRADA       = "FALSE;Su sesión ha expirado.;ERR-001";
    public static final String NOAUTENTICADO        = "FALSE;Debe iniciar sesión para realizar esta operación.;ERR-002";
    public static final String SINPERMISOS          = "FALSE;No tiene permisos para realizar esta operación.;ERR-003";
    public static final String SOLICITUDAJENA       = "FALSE;No tiene permisos para ver esta solicitud.;ERR-004";
    public static final String DATOSINVALIDOS       = "FALSE;Los datos enviados no son válidos.;ERR-005";
    public static final String SERVICIONODISPONIBLE = "FALSE;El servicio no está disponible en este momento. Intente más tarde.;ERR-006";
    public static final String ERRORINTERNO         = "FALSE;Ocurrió un error inesperado. Intente nuevamente.;ERR-099";

    private CodigosError() {
    }
}
