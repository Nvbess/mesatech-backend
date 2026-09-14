package cl.mesatech.ms_catalogo.controller;

import cl.mesatech.ms_catalogo.model.Categoria;
import cl.mesatech.ms_catalogo.model.Prioridad;
import cl.mesatech.ms_catalogo.service.CategoriaService;
import cl.mesatech.ms_catalogo.service.PrioridadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController 
@RequestMapping("/api/catalogo")
@RequiredArgsConstructor 
public class CatalogoController {
    
    private final CategoriaService categoriaService;
    private final PrioridadService prioridadService;

    // CATEGORIAS
    @GetMapping("/categorias")
    public List<Categoria> listarCategorias() {
        return categoriaService.listar();
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria crearCategoria(@RequestBody Categoria categoria) {
        return categoriaService.crear(categoria);
    }

    @PutMapping("/categorias/{id}")
    public Categoria actualizarCategoria(@PathVariable Long id, @RequestBody Categoria categoria) {
        return categoriaService.actualizar(id, categoria);
    }

    @DeleteMapping("/categorias/{id}")
    public ResponseEntity<Void> eliminarCategoria(@PathVariable Long id) {
        categoriaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    // PRIORIDADES
    @GetMapping("/prioridades")
    public List<Prioridad> listarPrioridades() {
        return prioridadService.listar();
    }

    @PostMapping("/prioridades")
    @ResponseStatus(HttpStatus.CREATED)
    public Prioridad crearPrioridad(@RequestBody Prioridad prioridad) {
        return prioridadService.crear(prioridad);
    }

    @PutMapping("/prioridades/{id}")
    public Prioridad actualizarPrioridad(@PathVariable Long id, @RequestBody Prioridad prioridad) {
        return prioridadService.actualizar(id, prioridad);
    }

    @DeleteMapping("/prioridades/{id}")
    public ResponseEntity<Void> eliminarPrioridad(@PathVariable Long id) {
        prioridadService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
