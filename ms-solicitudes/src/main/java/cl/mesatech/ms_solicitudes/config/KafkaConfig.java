package cl.mesatech.ms_solicitudes.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListenerConfigurer;
import org.springframework.kafka.config.KafkaListenerEndpointRegistrar;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import cl.mesatech.ms_solicitudes.kafka.KafkaTopicos;
import cl.mesatech.ms_solicitudes.kafka.RechazoKafka;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configuración Kafka de ms-solicitudes:
 * - Tópicos de negocio y de rechazos con exactamente 3 particiones (replicación 1: un solo broker).
 * - Conversor JSON -> DTO tipado según el parámetro del @KafkaListener.
 * - Validador Bean Validation para @Valid en los listeners.
 * - Manejo de errores: reintento acotado (3 intentos extra cada 1 s) para fallos transitorios;
 *   los datos inválidos (validación / JSON) no se reintentan y van directo a mesatech.rechazos.
 */
@Slf4j
@Configuration
public class KafkaConfig implements KafkaListenerConfigurer {

    private final LocalValidatorFactoryBean validator;

    public KafkaConfig(LocalValidatorFactoryBean validator) {
        this.validator = validator;
    }

    @Override
    public void configureKafkaListeners(KafkaListenerEndpointRegistrar registrar) {
        registrar.setValidator(validator);
    }

    @Bean
    public NewTopic topicoSolicitudCreada() {
        return TopicBuilder.name(KafkaTopicos.SOLICITUD_CREADA).partitions(KafkaTopicos.PARTICIONES).replicas(1).build();
    }

    @Bean
    public NewTopic topicoSolicitudEstado() {
        return TopicBuilder.name(KafkaTopicos.SOLICITUD_ESTADO).partitions(KafkaTopicos.PARTICIONES).replicas(1).build();
    }

    @Bean
    public NewTopic topicoRechazos() {
        return TopicBuilder.name(KafkaTopicos.RECHAZOS).partitions(KafkaTopicos.PARTICIONES).replicas(1).build();
    }

    /** Spring Boot inyecta este conversor en la fábrica de listeners: String JSON -> record del parámetro. */
    @Bean
    public RecordMessageConverter recordMessageConverter(JsonMapper jsonMapper) {
        return new StringJacksonJsonMessageConverter(jsonMapper);
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate,
                                                 JsonMapper jsonMapper,
                                                 @Value("${spring.application.name}") String servicio,
                                                 @Value("${app.kafka.reintentos:3}") long reintentos,
                                                 @Value("${app.kafka.espera-reintento-ms:1000}") long espera) {
        // El rechazo conserva la misma partición de origen en el tópico de rechazos.
        DeadLetterPublishingRecoverer dlt = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (ConsumerRecord<?, ?> r, Exception ex) -> new TopicPartition(KafkaTopicos.RECHAZOS, r.partition()));
        RechazoKafka rechazo = new RechazoKafka(jsonMapper, servicio);

        DefaultErrorHandler handler = new DefaultErrorHandler((r, ex) -> {
            rechazo.registrar(r, ex);
            dlt.accept(r, ex);
        }, new FixedBackOff(espera, reintentos));
        handler.setRetryListeners((r, ex, intento) -> rechazo.registrarReintento(r, ex, intento));
        // DeserializationException, MessageConversionException, MethodArgumentNotValidException, etc.
        // ya son NO reintentables por defecto en DefaultErrorHandler.
        return handler;
    }
}
