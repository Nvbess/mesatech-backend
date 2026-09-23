package cl.mesatech.bff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PrioridadRequest(
        @NotBlank(message = "nombre es obligatorio") String nombre,
        @NotNull(message = "nivel es obligatorio") Integer nivel,
        Boolean activo
) {
    public PrioridadRequest {
        if (activo == null) {
            activo = true;
        }
    }
}
