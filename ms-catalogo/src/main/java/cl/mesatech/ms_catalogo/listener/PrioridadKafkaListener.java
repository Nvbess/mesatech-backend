package cl.mesatech.ms_catalogo.listener;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import cl.mesatech.ms_catalogo.dto.event.PrioridadRenombradaEvent;
import cl.mesatech.ms_catalogo.kafka.KafkaTopicos;
import cl.mesatech.ms_catalogo.kafka.RegistroKafka;
import cl.mesatech.ms_catalogo.service.RevisionPrioridadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Consumidor de mesatech.prioridad.renombrada: valida el DTO y delega la regla al service. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PrioridadKafkaListener {

    private final RevisionPrioridadService revisionService;

    @KafkaListener(id = "listener-prioridad-renombrada", topics = KafkaTopicos.PRIORIDAD_RENOMBRADA,
            groupId = KafkaTopicos.GRUPO_PRIORIDAD_RENOMBRADA)
    public void onPrioridadRenombrada(@Payload @Valid PrioridadRenombradaEvent evento,
                                      @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                                      @Header(KafkaHeaders.OFFSET) long offset,
                                      @Header(value = KafkaHeaders.RECEIVED_KEY, required = false) String key) {
        try (var ctx = RegistroKafka.contexto("rol", "consumidor", "grupo", KafkaTopicos.GRUPO_PRIORIDAD_RENOMBRADA,
                "topico", KafkaTopicos.PRIORIDAD_RENOMBRADA, "particion", particion, "offset", offset,
                "key", key, "eventId", evento.eventId(), "prioridadId", evento.prioridadId())) {
            String resultado = revisionService.registrar(evento, particion, offset);
            try (var r = RegistroKafka.contexto("resultado", resultado)) {
                log.info("Evento procesado: prioridad {} '{}' -> '{}' = {}", evento.prioridadId(),
                        evento.nombreAnterior(), evento.nombreNuevo(), resultado);
            }
        }
    }
}
