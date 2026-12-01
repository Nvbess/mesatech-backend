package cl.mesatech.ms_solicitudes.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registra en el log de operación por qué se rechazó un evento: campo y motivo.
 * Nunca escribe el payload completo (podría contener datos personales).
 */
@Slf4j
public class RechazoKafka {

    private final JsonMapper jsonMapper;
    private final String servicio;

    public RechazoKafka(JsonMapper jsonMapper, String servicio) {
        this.jsonMapper = jsonMapper;
        this.servicio = servicio;
    }

    public void registrar(ConsumerRecord<?, ?> r, Exception ex) {
        String[] campoMotivo = campoYMotivo(ex);
        boolean datosInvalidos = esDatoInvalido(ex);
        try (var ctx = RegistroKafka.contexto("rol", "consumidor", "grupo", grupo(r.topic()),
                "topico", r.topic(), "particion", r.partition(), "offset", r.offset(),
                "key", r.key(), "eventId", eventId(r.value()),
                "resultado", datosInvalidos ? "RECHAZADO" : "FALLO_TRAS_REINTENTOS",
                "campo", campoMotivo[0], "motivo", campoMotivo[1],
                "destino", KafkaTopicos.RECHAZOS)) {
            log.warn("[{}] Evento rechazado: campo={} motivo={} -> enviado a {}", servicio,
                    campoMotivo[0], campoMotivo[1], KafkaTopicos.RECHAZOS);
        }
    }

    public void registrarReintento(ConsumerRecord<?, ?> r, Exception ex, int intento) {
        // Spring avisa cada entrega fallida; los datos inválidos no se reintentan, solo se rechazan.
        if (esDatoInvalido(ex)) {
            return;
        }
        try (var ctx = RegistroKafka.contexto("rol", "consumidor", "grupo", grupo(r.topic()),
                "topico", r.topic(), "particion", r.partition(), "offset", r.offset(),
                "key", r.key(), "eventId", eventId(r.value()), "resultado", "REINTENTO",
                "intento", intento, "motivo", raiz(ex).getClass().getSimpleName())) {
            log.warn("[{}] Fallo transitorio, reintento {}: {}", servicio, intento, raiz(ex).getMessage());
        }
    }

    static String grupo(String topico) {
        return switch (topico) {
            case KafkaTopicos.SOLICITUD_CREADA -> KafkaTopicos.GRUPO_SOLICITUD_CREADA;
            case KafkaTopicos.SOLICITUD_ESTADO -> KafkaTopicos.GRUPO_SOLICITUD_ESTADO;
            default -> null;
        };
    }

    private boolean esDatoInvalido(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof MethodArgumentNotValidException
                    || t instanceof org.springframework.messaging.converter.MessageConversionException
                    || t instanceof org.springframework.kafka.support.converter.ConversionException
                    || t instanceof org.springframework.kafka.support.serializer.DeserializationException) {
                return true;
            }
        }
        return false;
    }

    private String[] campoYMotivo(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof MethodArgumentNotValidException manv && manv.getBindingResult() != null) {
                for (ObjectError err : manv.getBindingResult().getAllErrors()) {
                    String campo = err instanceof FieldError fe ? fe.getField() : err.getObjectName();
                    return new String[]{campo, err.getDefaultMessage()};
                }
            }
            if (t instanceof org.springframework.messaging.converter.MessageConversionException
                    || t instanceof org.springframework.kafka.support.converter.ConversionException) {
                return new String[]{"payload", "JSON no convertible al contrato: " + recortar(raiz(t).getMessage())};
            }
        }
        Throwable raiz = raiz(ex);
        return new String[]{"-", raiz.getClass().getSimpleName() + ": " + recortar(raiz.getMessage())};
    }

    private String eventId(Object valor) {
        if (!(valor instanceof String json)) {
            return null;
        }
        try {
            JsonNode nodo = jsonMapper.readTree(json).get("eventId");
            return nodo == null ? null : nodo.asString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Throwable raiz(Throwable t) {
        Throwable r = t;
        while (r.getCause() != null && r.getCause() != r) {
            r = r.getCause();
        }
        return r;
    }

    private static String recortar(String s) {
        if (s == null) {
            return "";
        }
        String linea = s.replaceAll("\\s+", " ");
        return linea.length() > 200 ? linea.substring(0, 200) + "..." : linea;
    }
}
