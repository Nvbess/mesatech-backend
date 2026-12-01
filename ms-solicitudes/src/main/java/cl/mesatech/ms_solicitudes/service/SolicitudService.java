package cl.mesatech.ms_solicitudes.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import cl.mesatech.ms_solicitudes.client.CatalogoClient;
import cl.mesatech.ms_solicitudes.dto.event.EstadoCambiadoEvent;
import cl.mesatech.ms_solicitudes.dto.event.SolicitudCreadaEvent;
import cl.mesatech.ms_solicitudes.kafka.EventoProducer;
import cl.mesatech.ms_solicitudes.kafka.KafkaTopicos;

import cl.mesatech.ms_solicitudes.exception.CodigosError;
import cl.mesatech.ms_solicitudes.exception.MesaTechException;

import cl.mesatech.ms_solicitudes.model.EstadoSolicitud;
import cl.mesatech.ms_solicitudes.model.HistorialEstado;
import cl.mesatech.ms_solicitudes.model.Solicitud;
import cl.mesatech.ms_solicitudes.repository.HistorialRepository;
import cl.mesatech.ms_solicitudes.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class SolicitudService {
    
    private final SolicitudRepository solicitudRepository;
    private final HistorialRepository historialRepository;
    private final CategoriaLocalService categoriaLocalService;
    private final CatalogoClient catalogoClient;
    private final EventoProducer eventoProducer;

    private static final List<EstadoSolicitud> FLUJO_NORMAL = List.of(
            EstadoSolicitud.CREADA,
            EstadoSolicitud.ASIGNADA,
            EstadoSolicitud.EN_PROCESO,
            EstadoSolicitud.RESUELTA,
            EstadoSolicitud.CERRADA
    );

    public List<Solicitud> listarTodas() {
        return solicitudRepository.findAll();
    }

    public List<Solicitud> listarPorUsuario(String usuario) {
        return solicitudRepository.findByUsuarioSolicitante(usuario);
    }

    @Transactional
    public Solicitud crear(Solicitud solicitud) {
        if (!categoriaLocalService.existe(solicitud.getCategoriaId())) {
            throw new MesaTechException(HttpStatus.BAD_REQUEST, CodigosError.CATEGORIANODISPONIBLE,
                    "[SolicitudService.crear] Categoría no disponible localmente: " + solicitud.getCategoriaId());
        }

        CatalogoClient.PrioridadCatalogo prioridad = catalogoClient.obtenerPrioridad(solicitud.getPrioridadId());

        LocalDateTime ahora = LocalDateTime.now();
        solicitud.setEstado(EstadoSolicitud.CREADA);
        solicitud.setFechaCreacion(ahora);
        solicitud.setFechaActualizacion(ahora);

        Solicitud guardada = solicitudRepository.save(solicitud);

        // Evento Kafka originado por la operación real; key = solicitudId. Se envía tras el commit.
        SolicitudCreadaEvent evento = new SolicitudCreadaEvent(
                UUID.randomUUID().toString(), SolicitudCreadaEvent.TIPO, Instant.now(),
                guardada.getId(), guardada.getCategoriaId(), prioridad.id(),
                prioridad.nombre(), prioridad.nivel(), EstadoSolicitud.CREADA.name());
        eventoProducer.publicarTrasCommit(KafkaTopicos.SOLICITUD_CREADA, String.valueOf(guardada.getId()),
                evento.eventId(), evento);
        return guardada;
    }

    @Transactional
    public Solicitud cambiarEstado(Long id, EstadoSolicitud nuevoEstado) {
        Solicitud solicitud = obtenerPorId(id);

        EstadoSolicitud estadoActual = solicitud.getEstado();
        validarTransicion(estadoActual, nuevoEstado);

        historialRepository.save(HistorialEstado.builder()
                .solicitudId(id)
                .estadoAnterior(estadoActual)
                .estadoNuevo(nuevoEstado)
                .fecha(LocalDateTime.now())
                .build());

        solicitud.setEstado(nuevoEstado);
        solicitud.setFechaActualizacion(LocalDateTime.now());

        Solicitud guardada = solicitudRepository.save(solicitud);

        EstadoCambiadoEvent evento = new EstadoCambiadoEvent(
                UUID.randomUUID().toString(), EstadoCambiadoEvent.TIPO, Instant.now(),
                id, estadoActual.name(), nuevoEstado.name());
        eventoProducer.publicarTrasCommit(KafkaTopicos.SOLICITUD_ESTADO, String.valueOf(id),
                evento.eventId(), evento);
        return guardada;
    }

    public List<HistorialEstado> obtenerHistorial(Long solicitudId) {
        return historialRepository.findBySolicitudIdOrderByFechaAsc(solicitudId);
    }

    private void validarTransicion(EstadoSolicitud actual, EstadoSolicitud nuevo) {
        if (actual == EstadoSolicitud.CERRADA) {
            rechazar(CodigosError.SOLICITUDCERRADA, actual, nuevo);
        }
        if (actual == EstadoSolicitud.CANCELADA) {
            rechazar(CodigosError.SOLICITUDCANCELADA, actual, nuevo);
        }
        if (actual == nuevo) {
            rechazar(CodigosError.MISMOESTADO, actual, nuevo);
        }
        if (nuevo == EstadoSolicitud.CANCELADA) {
            return;
        }
        if (nuevo == EstadoSolicitud.RESUELTA && actual != EstadoSolicitud.EN_PROCESO) {
            rechazar(CodigosError.RESOLVERSINPROCESO, actual, nuevo);
        }
        if (nuevo == EstadoSolicitud.CERRADA && actual != EstadoSolicitud.RESUELTA) {
            rechazar(CodigosError.CERRARSINRESOLVER, actual, nuevo);
        }

        int idxActual = FLUJO_NORMAL.indexOf(actual);
        int idxNuevo = FLUJO_NORMAL.indexOf(nuevo);

        if (idxNuevo < idxActual) {
            rechazar(CodigosError.RETROCESOESTADO, actual, nuevo);
        }
        if (idxNuevo > idxActual + 1) {
            rechazar(CodigosError.SALTOESTADO, actual, nuevo);
        }
    }

    private void rechazar(String codigoError, EstadoSolicitud actual, EstadoSolicitud nuevo) {
        throw new MesaTechException(HttpStatus.BAD_REQUEST, codigoError,
                "[SolicitudService.validarTransicion] " + actual + " -> " + nuevo);
    }

    // API V2
    public Solicitud obtenerPorId(Long id) {
        return solicitudRepository.findById(id)
                .orElseThrow(() -> new MesaTechException(HttpStatus.NOT_FOUND, CodigosError.SOLICITUDNOENCONTRADA,
                        "[SolicitudService.obtenerPorId] Solicitud no encontrada: " + id));
    }   
}
