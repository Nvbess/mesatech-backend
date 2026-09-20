package cl.mesatech.ms_solicitudes.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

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

    public Solicitud crear(Solicitud solicitud) {
        LocalDateTime ahora = LocalDateTime.now();
        solicitud.setEstado(EstadoSolicitud.CREADA);
        solicitud.setFechaCreacion(ahora);
        solicitud.setFechaActualizacion(ahora);

        return solicitudRepository.save(solicitud);
    }

    public Solicitud cambiarEstado(Long id, EstadoSolicitud nuevoEstado) {
        Solicitud solicitud = solicitudRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("[SolicitudService.cambiarEstado] Solicitud no encontrada: " + id));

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

        return solicitudRepository.save(solicitud);
    }

    public List<HistorialEstado> obtenerHistorial(Long solicitudId) {
        return historialRepository.findBySolicitudIdOrderByFechaAsc(solicitudId);
    }

    private void validarTransicion(EstadoSolicitud actual, EstadoSolicitud nuevo) {
        if (actual == EstadoSolicitud.CERRADA || actual == EstadoSolicitud.CANCELADA) {
            throw new IllegalStateException("[SolicitudService.validarTransicion] No se puede cambiar el estado.");
        }

        if (nuevo == EstadoSolicitud.CANCELADA) {
            return;
        }

        if (nuevo == EstadoSolicitud.RESUELTA && actual != EstadoSolicitud.EN_PROCESO) {
            throw new IllegalStateException("[SolicitudService.validarTransicion] No se puede pasar a RESUELTA.");
        }

        int idxActual = FLUJO_NORMAL.indexOf(actual);
        int idxNuevo = FLUJO_NORMAL.indexOf(nuevo);

        if (idxNuevo != idxActual + 1) {
            throw new IllegalStateException("[SolicitudService.validarTransicion] Transición inválida.");
        }
    }

    // API V2
    public Solicitud obtenerPorId(Long id) {
        return solicitudRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "[SolicitudService.obtenerPorId] Solicitud no encontrada: " + id));
    }   
}
