package cl.mesatech.ms_solicitudes.listener;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import cl.mesatech.ms_solicitudes.dto.event.EstadoCambiadoEvent;
import cl.mesatech.ms_solicitudes.dto.event.SolicitudCreadaEvent;
import cl.mesatech.ms_solicitudes.kafka.KafkaTopicos;
import cl.mesatech.ms_solicitudes.kafka.RegistroKafka;
import cl.mesatech.ms_solicitudes.service.SeguimientoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Consumidores Kafka de ms-solicitudes. Reciben el DTO tipado y @Valid lo valida ANTES de entrar
 * al método; si falla, el DefaultErrorHandler registra el rechazo (campo + motivo) y lo envía a
 * mesatech.rechazos sin tocar la base de datos. La concurrencia se controla con KAFKA_CONCURRENCY.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeguimientoKafkaListener {

    private final SeguimientoService seguimientoService;

    /** Demora artificial por evento (ms) para reproducir el incidente de consumer lag. 0 = sin demora. */
    @Value("${app.kafka.demora-ms:0}")
    private long demoraMs;

    @KafkaListener(id = "listener-solicitud-creada", topics = KafkaTopicos.SOLICITUD_CREADA,
            groupId = KafkaTopicos.GRUPO_SOLICITUD_CREADA)
    public void onSolicitudCreada(@Payload @Valid SolicitudCreadaEvent evento,
                                  @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                                  @Header(KafkaHeaders.OFFSET) long offset,
                                  @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key) throws InterruptedException {
        try (var ctx = RegistroKafka.contexto("rol", "consumidor", "grupo", KafkaTopicos.GRUPO_SOLICITUD_CREADA,
                "topico", KafkaTopicos.SOLICITUD_CREADA, "particion", particion, "offset", offset,
                "key", key, "eventId", evento.eventId(), "solicitudId", evento.solicitudId())) {
            if (demoraMs > 0) {
                Thread.sleep(demoraMs);
            }
            String resultado = seguimientoService.registrarAtencion(evento, particion, offset);
            // Se registra después del commit de la transacción del service.
            try (var r = RegistroKafka.contexto("resultado", resultado)) {
                log.info("Evento procesado: solicitud {} -> {}", evento.solicitudId(), resultado);
            }
        }
    }

    @KafkaListener(id = "listener-solicitud-estado", topics = KafkaTopicos.SOLICITUD_ESTADO,
            groupId = KafkaTopicos.GRUPO_SOLICITUD_ESTADO)
    public void onEstadoCambiado(@Payload @Valid EstadoCambiadoEvent evento,
                                 @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                                 @Header(KafkaHeaders.OFFSET) long offset,
                                 @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key) {
        try (var ctx = RegistroKafka.contexto("rol", "consumidor", "grupo", KafkaTopicos.GRUPO_SOLICITUD_ESTADO,
                "topico", KafkaTopicos.SOLICITUD_ESTADO, "particion", particion, "offset", offset,
                "key", key, "eventId", evento.eventId(), "solicitudId", evento.solicitudId())) {
            String resultado = seguimientoService.registrarCambioEstado(evento, particion, offset);
            try (var r = RegistroKafka.contexto("resultado", resultado)) {
                log.info("Evento procesado: solicitud {} {} -> {} = {}", evento.solicitudId(),
                        evento.estadoAnterior(), evento.estadoNuevo(), resultado);
            }
        }
    }
}
