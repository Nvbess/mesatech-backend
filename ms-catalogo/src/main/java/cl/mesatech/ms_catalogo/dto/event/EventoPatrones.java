package cl.mesatech.ms_catalogo.dto.event;

/** Expresiones regulares compartidas por los contratos de eventos. */
public final class EventoPatrones {

    public static final String UUID = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private EventoPatrones() {
    }
}
