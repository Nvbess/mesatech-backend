package cl.mesatech.bff.controller;

import cl.mesatech.bff.service.SolicitudBffService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/v2/solicitudes")
@RequiredArgsConstructor
public class SolicitudV2Controller {

    private final SolicitudBffService service;

    @GetMapping("/{id}")
    public Map<String, Object> obtenerConHistorial(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.obtenerDetalleConHistorial(id, jwt);
    }
}