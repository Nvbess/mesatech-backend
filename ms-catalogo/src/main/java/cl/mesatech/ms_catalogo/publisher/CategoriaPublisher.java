package cl.mesatech.ms_catalogo.publisher;

import cl.mesatech.ms_catalogo.dto.CategoriaCreadaEvent;
import cl.mesatech.ms_catalogo.model.Categoria;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Component
@RequiredArgsConstructor
public class CategoriaPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key}")
    private String routingKey;

    // Publica el evento y espera la confirmación del broker.
    public CategoriaCreadaEvent publicarCategoriaCreada(Categoria categoria) {
        CategoriaCreadaEvent evento = new CategoriaCreadaEvent(
                UUID.randomUUID().toString(),
                CategoriaCreadaEvent.TIPO,
                Instant.now(),
                categoria.getId(),
                categoria.getNombre()
        );

        CorrelationData correlationData = new CorrelationData(evento.eventId());

        rabbitTemplate.convertAndSend(exchange, routingKey, evento, message -> {
            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            message.getMessageProperties().setMessageId(evento.eventId());
            return message;
        }, correlationData);

        try {
            CorrelationData.Confirm confirm = correlationData.getFuture().get(10, TimeUnit.SECONDS);
            if (!confirm.ack()) {
                throw new AmqpException("RabbitMQ no confirmó la publicación: " + confirm.reason());
            }
            if (correlationData.getReturned() != null) {
                throw new AmqpException("RabbitMQ no pudo dirigir el mensaje a una cola");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Se interrumpió la espera de confirmación", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("No se pudo confirmar la publicación en RabbitMQ", e);
        }

        log.info("[CategoriaPublisher] Evento confirmado por RabbitMQ: eventId={} categoriaId={} nombre={}",
                evento.eventId(), evento.categoriaId(), evento.nombre());
        return evento;
    }
}
