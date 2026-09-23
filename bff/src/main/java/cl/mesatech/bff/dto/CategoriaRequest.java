package cl.mesatech.bff.dto;

import jakarta.validation.constraints.NotBlank;

public record CategoriaRequest(
        @NotBlank(message = "nombre es obligatorio") String nombre,
        Boolean activo
) {
    public CategoriaRequest {
        if (activo == null) {
            activo = true;
        }
    }
}
