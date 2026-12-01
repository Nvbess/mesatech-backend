package cl.mesatech.ms_solicitudes.model;

public enum ResultadoSeguimiento {
    /** La solicitud pasó a RESUELTA o CERRADA: sale de atención. */
    SALIO_DE_ATENCION,
    /** Cualquier otro cambio válido: la solicitud continúa en seguimiento. */
    EN_SEGUIMIENTO
}
