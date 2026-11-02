package cl.mesatech.ms_solicitudes.listener;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import cl.mesatech.ms_solicitudes.dto.CategoriaCreadaMensaje;
import cl.mesatech.ms_solicitudes.service.CategoriaLocalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class CategoriaListener {

    private final CategoriaLocalService categoriaLocalService;

    @RabbitListener(queues = "${app.rabbitmq.queue}")
    public void consumirCategoriaCreada(CategoriaCreadaMensaje mensaje) {
        log.info("[CategoriaListener] Evento recibido: eventId={} categoriaId={} nombre={}",
                mensaje.eventId(), mensaje.categoriaId(), mensaje.nombre());
        categoriaLocalService.guardar(mensaje);
        log.info("[CategoriaListener] Categoría {} guardada en categorias_locales (eventId={})",
                mensaje.categoriaId(), mensaje.eventId());
    }
}
