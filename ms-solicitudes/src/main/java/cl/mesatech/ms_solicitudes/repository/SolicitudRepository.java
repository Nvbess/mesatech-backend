package cl.mesatech.ms_solicitudes.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.mesatech.ms_solicitudes.model.Solicitud;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {
    List<Solicitud> findByUsuarioSolicitante(String usuarioSolicitante);
}
