package cl.mesatech.ms_solicitudes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.mesatech.ms_solicitudes.model.SeguimientoEstado;

public interface SeguimientoEstadoRepository extends JpaRepository<SeguimientoEstado, Long> {
    boolean existsByEventId(String eventId);
    Optional<SeguimientoEstado> findByEventId(String eventId);
    List<SeguimientoEstado> findBySolicitudIdOrderByIdAsc(Long solicitudId);
}
