package cl.mesatech.ms_solicitudes.dto.event;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Contrato del tópico mesatech.solicitud.creada (key = solicitudId).
 * Contiene lo necesario para decidir si la solicitud requiere atención preferente.
 */
public record SolicitudCreadaEvent(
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

        @NotNull(message = "categoriaId es obligatorio")
        @Positive(message = "categoriaId debe ser mayor que 0")
        Long categoriaId,

        @NotNull(message = "prioridadId es obligatorio")
        @Positive(message = "prioridadId debe ser mayor que 0")
        Long prioridadId,

        @NotBlank(message = "prioridadNombre es obligatorio")
        @Size(max = 100, message = "prioridadNombre admite máximo 100 caracteres")
        String prioridadNombre,

        @NotNull(message = "prioridadNivel es obligatorio")
        @Min(value = 1, message = "prioridadNivel debe estar entre 1 y 10")
        @Max(value = 10, message = "prioridadNivel debe estar entre 1 y 10")
        Integer prioridadNivel,

        @NotBlank(message = "estado es obligatorio")
        @Pattern(regexp = "CREADA", message = "una solicitud recién creada debe tener estado CREADA")
        String estado
) {
    public static final String TIPO = "SOLICITUD_CREADA";
}
