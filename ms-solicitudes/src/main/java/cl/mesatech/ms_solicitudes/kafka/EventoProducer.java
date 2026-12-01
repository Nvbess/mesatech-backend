package cl.mesatech.ms_solicitudes.kafka;

import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publica eventos de negocio en Kafka como JSON. El envío se hace después del commit de la
 * operación que lo origina, así nunca se anuncia un cambio que terminó en rollback.
 * Registra ENVIADO (con partición y offset confirmados por el broker, acks=all) o FALLO_ENVIO.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventoProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    @Value("${spring.application.name}")
    private String servicio;

    public void publicarTrasCommit(String topico, String key, String eventId, Object evento) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publicar(topico, key, eventId, evento);
                }
            });
        } else {
            publicar(topico, key, eventId, evento);
        }
    }

    public void publicar(String topico, String key, String eventId, Object evento) {
        String json = jsonMapper.writeValueAsString(evento);
        try {
            kafkaTemplate.send(topico, key, json).whenComplete((resultado, error) -> registrarEnvio(topico, key, eventId, resultado == null ? null : resultado.getRecordMetadata(), error));
        } catch (RuntimeException ex) {
            registrarEnvio(topico, key, eventId, null, ex);
        }
    }

    private void registrarEnvio(String topico, String key, String eventId, RecordMetadata md, Throwable error) {
        try (var ctx = RegistroKafka.contexto(
                "rol", "productor", "topico", topico, "key", key, "eventId", eventId,
                "particion", md == null ? null : md.partition(),
                "offset", md == null ? null : md.offset())) {
            if (error == null) {
                RegistroKafka.put("resultado", "ENVIADO");
                log.info("[{}] Evento confirmado por Kafka", servicio);
            } else {
                RegistroKafka.put("resultado", "FALLO_ENVIO");
                RegistroKafka.put("motivo", error.getClass().getSimpleName());
                log.error("[{}] No se pudo enviar el evento tras los reintentos del productor: {}", servicio, error.getMessage());
            }
        } finally {
            org.slf4j.MDC.remove("resultado");
            org.slf4j.MDC.remove("motivo");
        }
    }
}
