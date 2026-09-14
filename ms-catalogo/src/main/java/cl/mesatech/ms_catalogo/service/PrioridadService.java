package cl.mesatech.ms_catalogo.service;

import java.util.List;

import org.springframework.stereotype.Service;

import cl.mesatech.ms_catalogo.model.Prioridad;
import cl.mesatech.ms_catalogo.repository.PrioridadRepository;
import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class PrioridadService {
    
    private final PrioridadRepository prioridadRepository;

    public List<Prioridad> listar() {
        return prioridadRepository.findAll();
    }

    public Prioridad crear(Prioridad prioridad) {
        return prioridadRepository.save(prioridad);
    }

    public Prioridad actualizar(Long id, Prioridad datos) {
        Prioridad prioridadExistente = prioridadRepository.findById(id).orElseThrow(() -> new RuntimeException("[PrioridadService.actualizar] Prioridad no encontrada con id: " + id));

        prioridadExistente.setNombre(datos.getNombre());
        prioridadExistente.setNivel(datos.getNivel());
        prioridadExistente.setActivo(datos.isActivo());
        
        return prioridadRepository.save(prioridadExistente);
    }

    public void eliminar(Long id) {
        Prioridad prioridadExistente = prioridadRepository.findById(id).orElseThrow(() -> new RuntimeException("[PrioridadService.eliminar] Prioridad no encontrada con id: " + id));
        prioridadRepository.delete(prioridadExistente);
    }
}
