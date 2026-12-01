package cl.mesatech.ms_solicitudes.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.mesatech.ms_solicitudes.dto.event.EstadoCambiadoEvent;
import cl.mesatech.ms_solicitudes.dto.event.SolicitudCreadaEvent;
import cl.mesatech.ms_solicitudes.model.AtencionSolicitud;
import cl.mesatech.ms_solicitudes.model.EstadoSolicitud;
import cl.mesatech.ms_solicitudes.model.SeguimientoEstado;
import cl.mesatech.ms_solicitudes.repository.AtencionSolicitudRepository;
import cl.mesatech.ms_solicitudes.repository.SeguimientoEstadoRepository;
import lombok.RequiredArgsConstructor;

/**
 * Aplica las reglas de los eventos Kafka y persiste el resultado en el RDS de ms-solicitudes.
 * Es idempotente por eventId: si Kafka reentrega un evento ya guardado, no se duplica la fila.
 */
@Service
@RequiredArgsConstructor
public class SeguimientoService {

    public static final String DUPLICADO = "DUPLICADO";

    private final AtencionSolicitudRepository atencionRepository;
    private final SeguimientoEstadoRepository seguimientoRepository;
    private final ReglasAtencion reglas;

    /** @return el tipo de atención decidido, o DUPLICADO si el evento ya se había procesado. */
    @Transactional
    public String registrarAtencion(SolicitudCreadaEvent e, int particion, long offset) {
        if (atencionRepository.existsByEventId(e.eventId())) {
            return DUPLICADO;
        }
        AtencionSolicitud fila = atencionRepository.save(AtencionSolicitud.builder()
                .eventId(e.eventId())
                .solicitudId(e.solicitudId())
                .prioridadId(e.prioridadId())
                .prioridadNombre(e.prioridadNombre())
                .prioridadNivel(e.prioridadNivel())
                .tipoAtencion(reglas.tipoAtencion(e.prioridadNombre()))
                .ocurridoEn(e.ocurridoEn())
                .procesadoEn(Instant.now())
                .particion(particion)
                .offset(offset)
                .build());
        return fila.getTipoAtencion().name();
    }

    /** @return SALIO_DE_ATENCION / EN_SEGUIMIENTO, o DUPLICADO. */
    @Transactional
    public String registrarCambioEstado(EstadoCambiadoEvent e, int particion, long offset) {
        if (seguimientoRepository.existsByEventId(e.eventId())) {
            return DUPLICADO;
        }
        EstadoSolicitud nuevo = EstadoSolicitud.valueOf(e.estadoNuevo());
        SeguimientoEstado fila = seguimientoRepository.save(SeguimientoEstado.builder()
                .eventId(e.eventId())
                .solicitudId(e.solicitudId())
                .estadoAnterior(EstadoSolicitud.valueOf(e.estadoAnterior()))
                .estadoNuevo(nuevo)
                .resultado(reglas.resultadoCambio(nuevo))
                .ocurridoEn(e.ocurridoEn())
                .procesadoEn(Instant.now())
                .particion(particion)
                .offset(offset)
                .build());
        return fila.getResultado().name();
    }

    public List<AtencionSolicitud> atenciones() {
        return atencionRepository.findAll();
    }

    public List<AtencionSolicitud> atencionesDe(Long solicitudId) {
        return atencionRepository.findBySolicitudIdOrderByIdAsc(solicitudId);
    }

    public List<SeguimientoEstado> seguimientoDe(Long solicitudId) {
        return seguimientoRepository.findBySolicitudIdOrderByIdAsc(solicitudId);
    }
}
