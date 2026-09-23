package cl.mesatech.bff.dto;

import jakarta.validation.constraints.NotBlank;

public record CambioEstadoRequest(
        @NotBlank(message = "estado es obligatorio") String estado
) {}
