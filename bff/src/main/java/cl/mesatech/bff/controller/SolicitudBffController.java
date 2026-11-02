package cl.mesatech.bff.controller;

import cl.mesatech.bff.dto.CambioEstadoRequest;
import cl.mesatech.bff.dto.SolicitudRequest;
import cl.mesatech.bff.service.SolicitudBffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/solicitudes")
@RequiredArgsConstructor
public class SolicitudBffController {

    private final SolicitudBffService service;

    @GetMapping
    public List<Map<String, Object>> listarTodas() {
        return service.listarTodas();
    }

    @GetMapping("/mias")
    public List<Map<String, Object>> listarMias(@AuthenticationPrincipal Jwt jwt) {
        return service.listarMias(jwt);
    }

    // Categorías ya recibidas por ms-solicitudes vía RabbitMQ (copia local)
    @GetMapping("/categorias")
    public List<Map<String, Object>> categoriasDisponibles() {
        return service.categoriasDisponibles();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crear(@Valid @RequestBody SolicitudRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.crear(request, jwt);
    }

    @PatchMapping("/{id}/estado")
    public Map<String, Object> cambiarEstado(@PathVariable Long id, @Valid @RequestBody CambioEstadoRequest request) {
        return service.cambiarEstado(id, request);
    }

    @GetMapping("/{id}/historial")
    public List<Map<String, Object>> historial(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.historial(id, jwt);
    }
}