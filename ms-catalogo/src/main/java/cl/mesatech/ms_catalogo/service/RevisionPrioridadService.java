package cl.mesatech.ms_catalogo.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.mesatech.ms_catalogo.dto.event.PrioridadRenombradaEvent;
import cl.mesatech.ms_catalogo.model.ResultadoRevision;
import cl.mesatech.ms_catalogo.model.RevisionPrioridad;
import cl.mesatech.ms_catalogo.repository.RevisionPrioridadRepository;
import lombok.RequiredArgsConstructor;

/**
 * Regla: si los nombres son iguales al ignorar mayúsculas y TODOS los espacios, es una
 * CORRECCION_FORMATO; cualquier otra diferencia (letras, tildes, números) REQUIERE_REVISION.
 */
@Service
@RequiredArgsConstructor
public class RevisionPrioridadService {

    public static final String DUPLICADO = "DUPLICADO";

    private final RevisionPrioridadRepository repository;

    public static ResultadoRevision clasificar(String anterior, String nuevo) {
        return normalizar(anterior).equals(normalizar(nuevo))
                ? ResultadoRevision.CORRECCION_FORMATO
                : ResultadoRevision.REQUIERE_REVISION;
    }

    static String normalizar(String texto) {
        return texto == null ? "" : texto.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    @Transactional
    public String registrar(PrioridadRenombradaEvent e, int particion, long offset) {
        if (repository.existsByEventId(e.eventId())) {
            return DUPLICADO;
        }
        RevisionPrioridad fila = repository.save(RevisionPrioridad.builder()
                .eventId(e.eventId())
                .prioridadId(e.prioridadId())
                .nombreAnterior(e.nombreAnterior())
                .nombreNuevo(e.nombreNuevo())
                .resultado(clasificar(e.nombreAnterior(), e.nombreNuevo()))
                .ocurridoEn(e.ocurridoEn())
                .procesadoEn(Instant.now())
                .particion(particion)
                .offset(offset)
                .build());
        return fila.getResultado().name();
    }

    public List<RevisionPrioridad> listar() {
        return repository.findAll();
    }

    public List<RevisionPrioridad> dePrioridad(Long prioridadId) {
        return repository.findByPrioridadIdOrderByIdAsc(prioridadId);
    }
}
