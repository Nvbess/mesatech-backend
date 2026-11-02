package cl.mesatech.ms_solicitudes.dto;

import java.time.Instant;

public record CategoriaCreadaMensaje(
        String eventId,
        String tipoEvento,
        Instant fechaEvento,
        Long categoriaId,
        String nombre
) {
}
