package cl.mesatech.ms_solicitudes.dto.event;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

/**
 * Contrato del tópico mesatech.solicitud.estado (key = solicitudId, la misma que la creación,
 * así todos los eventos de una solicitud quedan ordenados en la misma partición).
 */
public record EstadoCambiadoEvent(
        @NotBlank(message = "eventId es obligatorio")
        @Pattern(regexp = EventoPatrones.UUID, message = "eventId debe ser un UUID")
        String eventId,

        @NotBlank(message = "tipo es obligatorio")
        @Pattern(regexp = TIPO, message = "tipo debe ser " + TIPO)
        String tipo,

        @NotNull(message = "ocurridoEn es obligatorio")
        @PastOrPresent(message = "ocurridoEn no puede estar en el futuro")
        Instant ocurridoEn,

        @NotNull(message = "solicitudId es obligatorio")
        @Positive(message = "solicitudId debe ser mayor que 0")
        Long solicitudId,

        @NotBlank(message = "estadoAnterior es obligatorio")
        @Pattern(regexp = EventoPatrones.ESTADOS, message = "estadoAnterior no es un estado válido")
        String estadoAnterior,

        @NotBlank(message = "estadoNuevo es obligatorio")
        @Pattern(regexp = EventoPatrones.ESTADOS, message = "estadoNuevo no es un estado válido")
        String estadoNuevo
) {
    public static final String TIPO = "SOLICITUD_ESTADO_CAMBIADO";

    @JsonIgnore
    @AssertTrue(message = "estadoNuevo debe ser distinto de estadoAnterior")
    public boolean isCambioReal() {
        return estadoAnterior == null || !estadoAnterior.equals(estadoNuevo);
    }
}
