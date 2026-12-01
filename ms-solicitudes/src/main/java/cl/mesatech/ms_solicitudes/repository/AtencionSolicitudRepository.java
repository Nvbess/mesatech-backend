package cl.mesatech.ms_solicitudes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.mesatech.ms_solicitudes.model.AtencionSolicitud;

public interface AtencionSolicitudRepository extends JpaRepository<AtencionSolicitud, Long> {
    boolean existsByEventId(String eventId);
    Optional<AtencionSolicitud> findByEventId(String eventId);
    List<AtencionSolicitud> findBySolicitudIdOrderByIdAsc(Long solicitudId);
}
