package cl.mesatech.ms_solicitudes.kafka;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.MDC;

/**
 * Agrega campos de contexto (grupo, tópico, partición, offset, key, eventId, resultado...)
 * al MDC para que queden como columnas en operacion.jsonl. Se usa con try-with-resources.
 */
public final class RegistroKafka {

    public interface Contexto extends AutoCloseable {
        @Override
        void close();
    }

    private RegistroKafka() {
    }

    /** Recibe pares clave/valor: contexto("topico", t, "particion", p, ...). Los null se omiten. */
    public static Contexto contexto(Object... claveValor) {
        List<String> claves = new ArrayList<>();
        for (int i = 0; i + 1 < claveValor.length; i += 2) {
            String clave = String.valueOf(claveValor[i]);
            Object valor = claveValor[i + 1];
            if (valor != null) {
                MDC.put(clave, String.valueOf(valor));
                claves.add(clave);
            }
        }
        return () -> claves.forEach(MDC::remove);
    }

    public static void put(String clave, Object valor) {
        if (valor != null) {
            MDC.put(clave, String.valueOf(valor));
        }
    }
}
