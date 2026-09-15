package cl.mesatech.bff.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController 
public class PublicController {
    
    @GetMapping ("/public/hola")
    public Map<String, String> hola() {
        return Map.of("mensaje", "Hola, esto es un endpoint público.");
    }
}
