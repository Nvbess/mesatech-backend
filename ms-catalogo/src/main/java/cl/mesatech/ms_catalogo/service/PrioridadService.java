package cl.mesatech.ms_catalogo.service;

import java.util.List;

import cl.mesatech.ms_catalogo.exception.CodigosError;
import cl.mesatech.ms_catalogo.exception.MesaTechException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import cl.mesatech.ms_catalogo.dto.event.PrioridadRenombradaEvent;
import cl.mesatech.ms_catalogo.kafka.EventoProducer;
import cl.mesatech.ms_catalogo.kafka.KafkaTopicos;

import cl.mesatech.ms_catalogo.model.Prioridad;
import cl.mesatech.ms_catalogo.repository.PrioridadRepository;
import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class PrioridadService {
    
    private final PrioridadRepository prioridadRepository;
    private final EventoProducer eventoProducer;

    public List<Prioridad> listar() {
        return prioridadRepository.findAll();
    }

    public Prioridad crear(Prioridad prioridad) {
        return prioridadRepository.save(prioridad);
    }

    @Transactional
    public Prioridad actualizar(Long id, Prioridad datos) {
        Prioridad prioridadExistente = prioridadRepository.findById(id).orElseThrow(() -> new MesaTechException(HttpStatus.NOT_FOUND, CodigosError.PRIORIDADNOENCONTRADA, "[PrioridadService.actualizar] Prioridad no encontrada con id: " + id));

        String nombreAnterior = prioridadExistente.getNombre();

        prioridadExistente.setNombre(datos.getNombre());
        prioridadExistente.setNivel(datos.getNivel());
        prioridadExistente.setActivo(datos.isActivo());

        Prioridad guardada = prioridadRepository.save(prioridadExistente);

        // Solo un cambio real de nombre origina el evento (key = prioridadId), tras el commit.
        if (!nombreAnterior.equals(guardada.getNombre())) {
            PrioridadRenombradaEvent evento = new PrioridadRenombradaEvent(
                    UUID.randomUUID().toString(), PrioridadRenombradaEvent.TIPO, Instant.now(),
                    guardada.getId(), nombreAnterior, guardada.getNombre(), guardada.getNivel());
            eventoProducer.publicarTrasCommit(KafkaTopicos.PRIORIDAD_RENOMBRADA, String.valueOf(guardada.getId()),
                    evento.eventId(), evento);
        }
        return guardada;
    }

    public void eliminar(Long id) {
        Prioridad prioridadExistente = prioridadRepository.findById(id).orElseThrow(() -> new MesaTechException(HttpStatus.NOT_FOUND, CodigosError.PRIORIDADNOENCONTRADA, "[PrioridadService.eliminar] Prioridad no encontrada con id: " + id));
        prioridadRepository.delete(prioridadExistente);
    }
}
