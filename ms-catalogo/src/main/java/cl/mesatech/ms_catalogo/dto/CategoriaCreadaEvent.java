package cl.mesatech.ms_catalogo.dto;

import java.time.Instant;

public record CategoriaCreadaEvent(
        String eventId,
        String tipoEvento,
        Instant fechaEvento,
        Long categoriaId,
        String nombre
) {
    public static final String TIPO = "CATEGORIA_CREADA";
}
