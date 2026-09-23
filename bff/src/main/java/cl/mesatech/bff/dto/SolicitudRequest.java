package cl.mesatech.bff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SolicitudRequest(
        @NotBlank(message = "titulo es obligatorio") String titulo,
        @NotBlank(message = "descripcion es obligatoria") String descripcion,
        @NotNull(message = "categoriaId es obligatorio") Long categoriaId,
        @NotNull(message = "prioridadId es obligatorio") Long prioridadId
) {}
