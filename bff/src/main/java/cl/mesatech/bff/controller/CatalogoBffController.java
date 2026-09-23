package cl.mesatech.bff.controller;

import cl.mesatech.bff.dto.CategoriaRequest;
import cl.mesatech.bff.dto.PrioridadRequest;
import cl.mesatech.bff.service.CatalogoBffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/catalogo")
@RequiredArgsConstructor
public class CatalogoBffController {

    private final CatalogoBffService service;

    @GetMapping("/categorias")
    public List<Map<String, Object>> listarCategorias() {
        return service.listarCategorias();
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearCategoria(@Valid @RequestBody CategoriaRequest request) {
        return service.crearCategoria(request);
    }

    @PutMapping("/categorias/{id}")
    public Map<String, Object> actualizarCategoria(@PathVariable Long id, @Valid @RequestBody CategoriaRequest request) {
        return service.actualizarCategoria(id, request);
    }

    @DeleteMapping("/categorias/{id}")
    public ResponseEntity<Void> eliminarCategoria(@PathVariable Long id) {
        service.eliminarCategoria(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/prioridades")
    public List<Map<String, Object>> listarPrioridades() {
        return service.listarPrioridades();
    }

    @PostMapping("/prioridades")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearPrioridad(@Valid @RequestBody PrioridadRequest request) {
        return service.crearPrioridad(request);
    }

    @PutMapping("/prioridades/{id}")
    public Map<String, Object> actualizarPrioridad(@PathVariable Long id, @Valid @RequestBody PrioridadRequest request) {
        return service.actualizarPrioridad(id, request);
    }

    @DeleteMapping("/prioridades/{id}")
    public ResponseEntity<Void> eliminarPrioridad(@PathVariable Long id) {
        service.eliminarPrioridad(id);
        return ResponseEntity.noContent().build();
    }
}