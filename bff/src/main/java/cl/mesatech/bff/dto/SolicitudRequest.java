package cl.mesatech.bff.dto;

public record SolicitudRequest(
        String titulo,
        String descripcion,
        Long categoriaId,
        Long prioridadId
) {}