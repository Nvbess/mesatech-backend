package cl.mesatech.ms_solicitudes.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.mesatech.ms_solicitudes.model.AtencionSolicitud;
import cl.mesatech.ms_solicitudes.service.SeguimientoService;
import lombok.RequiredArgsConstructor;

/** Consulta de los resultados escritos por los consumidores Kafka (evidencia en RDS). */
@RestController
@RequestMapping("/api/seguimiento")
@RequiredArgsConstructor
public class SeguimientoController {

    private final SeguimientoService seguimientoService;

    @GetMapping("/atencion")
    public List<AtencionSolicitud> atenciones() {
        return seguimientoService.atenciones();
    }

    @GetMapping("/solicitudes/{id}")
    public Map<String, Object> deSolicitud(@PathVariable Long id) {
        return Map.of(
                "atencion", seguimientoService.atencionesDe(id),
                "estados", seguimientoService.seguimientoDe(id));
    }
}
