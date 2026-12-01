package cl.mesatech.ms_solicitudes.dto.event;

/** Expresiones regulares compartidas por los contratos de eventos. */
public final class EventoPatrones {

    public static final String UUID = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";
    public static final String ESTADOS = "CREADA|ASIGNADA|EN_PROCESO|RESUELTA|CERRADA|CANCELADA";

    private EventoPatrones() {
    }
}
