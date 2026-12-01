package cl.mesatech.ms_catalogo.dto.event;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Contrato del tópico mesatech.prioridad.renombrada (key = prioridadId: todos los cambios de
 * una misma prioridad quedan en orden en la misma partición).
 */
public record PrioridadRenombradaEvent(
        @NotBlank(message = "eventId es obligatorio")
        @Pattern(regexp = EventoPatrones.UUID, message = "eventId debe ser un UUID")
        String eventId,

        @NotBlank(message = "tipo es obligatorio")
        @Pattern(regexp = TIPO, message = "tipo debe ser " + TIPO)
        String tipo,

        @NotNull(message = "ocurridoEn es obligatorio")
        @PastOrPresent(message = "ocurridoEn no puede estar en el futuro")
        Instant ocurridoEn,

        @NotNull(message = "prioridadId es obligatorio")
        @Positive(message = "prioridadId debe ser mayor que 0")
        Long prioridadId,

        @NotBlank(message = "nombreAnterior es obligatorio")
        @Size(max = 100, message = "nombreAnterior admite máximo 100 caracteres")
        String nombreAnterior,

        @NotBlank(message = "nombreNuevo es obligatorio")
        @Size(max = 100, message = "nombreNuevo admite máximo 100 caracteres")
        String nombreNuevo,

        @NotNull(message = "nivel es obligatorio")
        @Min(value = 1, message = "nivel debe estar entre 1 y 10")
        @Max(value = 10, message = "nivel debe estar entre 1 y 10")
        Integer nivel
) {
    public static final String TIPO = "PRIORIDAD_RENOMBRADA";

    @JsonIgnore
    @AssertTrue(message = "nombreNuevo debe ser distinto de nombreAnterior")
    public boolean isCambioReal() {
        return nombreAnterior == null || !nombreAnterior.equals(nombreNuevo);
    }
}
