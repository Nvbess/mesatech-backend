package cl.mesatech.ms_catalogo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.mesatech.ms_catalogo.model.RevisionPrioridad;

public interface RevisionPrioridadRepository extends JpaRepository<RevisionPrioridad, Long> {
    boolean existsByEventId(String eventId);
    List<RevisionPrioridad> findByPrioridadIdOrderByIdAsc(Long prioridadId);
}
