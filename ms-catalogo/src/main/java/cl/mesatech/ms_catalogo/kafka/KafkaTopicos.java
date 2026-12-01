package cl.mesatech.ms_catalogo.kafka;

/** Tópicos y grupo Kafka de ms-catalogo (3 particiones por tópico). */
public final class KafkaTopicos {

    public static final String PRIORIDAD_RENOMBRADA = "mesatech.prioridad.renombrada";
    public static final String RECHAZOS = "mesatech.rechazos";

    public static final String GRUPO_PRIORIDAD_RENOMBRADA = "grp-revision-catalogo";

    public static final int PARTICIONES = 3;

    private KafkaTopicos() {
    }
}
