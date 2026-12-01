package cl.mesatech.ms_catalogo.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.mesatech.ms_catalogo.model.RevisionPrioridad;
import cl.mesatech.ms_catalogo.service.RevisionPrioridadService;
import lombok.RequiredArgsConstructor;

/** Evidencia en RDS de las revisiones de nombre de prioridad generadas por Kafka. */
@RestController
@RequestMapping("/api/catalogo/revisiones")
@RequiredArgsConstructor
public class RevisionController {

    private final RevisionPrioridadService revisionService;

    @GetMapping
    public List<RevisionPrioridad> listar() {
        return revisionService.listar();
    }

    @GetMapping("/prioridades/{id}")
    public List<RevisionPrioridad> dePrioridad(@PathVariable Long id) {
        return revisionService.dePrioridad(id);
    }
}
