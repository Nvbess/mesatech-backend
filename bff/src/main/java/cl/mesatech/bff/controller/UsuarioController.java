package cl.mesatech.bff.controller;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController 
public class UsuarioController {
    
    @GetMapping("/api/usuario")
    public Map<String, Object> usuario(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "usuario", jwt.getClaimAsString("preferred_username"),
                "nombre", jwt.getClaimAsString("name"),
                "oid", jwt.getClaimAsString("oid")
        );
    }
}
