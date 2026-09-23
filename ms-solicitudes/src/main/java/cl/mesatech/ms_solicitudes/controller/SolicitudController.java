package cl.mesatech.ms_solicitudes.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import cl.mesatech.ms_solicitudes.exception.CodigosError;
import cl.mesatech.ms_solicitudes.exception.MesaTechException;
import org.springframework.web.bind.annotation.*;

import cl.mesatech.ms_solicitudes.model.EstadoSolicitud;
import cl.mesatech.ms_solicitudes.model.HistorialEstado;
import cl.mesatech.ms_solicitudes.model.Solicitud;
import cl.mesatech.ms_solicitudes.service.SolicitudService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/solicitudes")
@RequiredArgsConstructor 
public class SolicitudController {
    
    private final SolicitudService solicitudService;

    @GetMapping
    public List<Solicitud> listarTodas() {
        return solicitudService.listarTodas();
    }

    @GetMapping("/mias")
    public List<Solicitud> listarMias(@RequestParam String usuario) {
        return solicitudService.listarPorUsuario(usuario);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Solicitud crear(@RequestBody Solicitud solicitud) {
        return solicitudService.crear(solicitud);
    }

    @PatchMapping("/{id}/estado")
    public Solicitud cambiarEstado(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String estado = body.get("estado");
        if (estado == null || estado.isBlank()) {
            throw new MesaTechException(HttpStatus.BAD_REQUEST, CodigosError.ESTADOOBLIGATORIO);
        }

        EstadoSolicitud nuevoEstado;
        try {
            nuevoEstado = EstadoSolicitud.valueOf(estado);
        } catch (IllegalArgumentException ex) {
            throw new MesaTechException(HttpStatus.BAD_REQUEST, CodigosError.ESTADONOVALIDO,
                    "[SolicitudController.cambiarEstado] Estado inválido: " + estado);
        }

        return solicitudService.cambiarEstado(id, nuevoEstado);
    }

    @GetMapping("/{id}/historial")
    public List<HistorialEstado> historial(@PathVariable Long id) {
        return solicitudService.obtenerHistorial(id);
    }

    // API V2
    @GetMapping("/{id}")
    public Solicitud obtenerPorId(@PathVariable Long id) {
        return solicitudService.obtenerPorId(id);
    }
}
