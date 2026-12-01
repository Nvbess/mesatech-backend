package cl.mesatech.ms_solicitudes.exception;

/**
 * Códigos de error de ms-solicitudes. Rango ERR-100 a ERR-199.
 * Formato: "EXITO;MENSAJE PARA EL USUARIO;CODIGO".
 */
public final class CodigosError {

    public static final String SOLICITUDNOENCONTRADA = "FALSE;La solicitud indicada no existe.;ERR-100";
    public static final String ESTADOOBLIGATORIO     = "FALSE;Debe indicar el nuevo estado de la solicitud.;ERR-101";
    public static final String ESTADONOVALIDO        = "FALSE;El estado indicado no es válido.;ERR-102";
    public static final String DATOSINVALIDOS        = "FALSE;Los datos de la solicitud no son válidos.;ERR-106";
    public static final String CATEGORIANODISPONIBLE = "FALSE;La categoría aún no está disponible en Solicitudes.;ERR-111";
    public static final String PRIORIDADNODISPONIBLE = "FALSE;La prioridad indicada no existe en el catálogo.;ERR-112";
    public static final String CATALOGONODISPONIBLE  = "FALSE;El catálogo no está disponible, intente nuevamente.;ERR-113";

    // Flujo de estados: CREADA -> ASIGNADA -> EN_PROCESO -> RESUELTA -> CERRADA (+ CANCELADA)
    public static final String RESOLVERSINPROCESO    = "FALSE;La solicitud solo puede resolverse si está EN_PROCESO.;ERR-103";
    public static final String SOLICITUDCERRADA      = "FALSE;La solicitud está CERRADA y no admite más cambios.;ERR-104";
    public static final String SALTOESTADO           = "FALSE;Solo se puede avanzar un estado a la vez en el flujo.;ERR-105";
    public static final String SOLICITUDCANCELADA    = "FALSE;La solicitud está CANCELADA y no admite más cambios.;ERR-107";
    public static final String RETROCESOESTADO       = "FALSE;No se puede volver a un estado anterior del flujo.;ERR-108";
    public static final String MISMOESTADO           = "FALSE;La solicitud ya se encuentra en el estado indicado.;ERR-109";
    public static final String CERRARSINRESOLVER     = "FALSE;La solicitud solo puede cerrarse si está RESUELTA.;ERR-110";

    public static final String ERRORINTERNO          = "FALSE;Ocurrió un error inesperado en el servicio de solicitudes.;ERR-199";

    private CodigosError() {
    }
}
