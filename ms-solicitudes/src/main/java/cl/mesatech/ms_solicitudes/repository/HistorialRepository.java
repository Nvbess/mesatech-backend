package cl.mesatech.ms_solicitudes.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.mesatech.ms_solicitudes.model.HistorialEstado;

public interface HistorialRepository extends JpaRepository<HistorialEstado, Long> {
    List<HistorialEstado> findBySolicitudIdOrderByFechaAsc(Long solicitudId);
}
