package cl.mesatech.ms_solicitudes.kafka;

/**
 * Nombres de tópicos y grupos Kafka usados por ms-solicitudes.
 * Cada hecho de negocio tiene su propio tópico (3 particiones) y su propio grupo de consumo,
 * para que el lag se mida por grupo + tópico sin mezclar flujos.
 */
public final class KafkaTopicos {

    public static final String SOLICITUD_CREADA = "mesatech.solicitud.creada";
    public static final String SOLICITUD_ESTADO = "mesatech.solicitud.estado";
    public static final String RECHAZOS = "mesatech.rechazos";

    public static final String GRUPO_SOLICITUD_CREADA = "grp-atencion-solicitudes";
    public static final String GRUPO_SOLICITUD_ESTADO = "grp-seguimiento-estados";

    public static final int PARTICIONES = 3;

    private KafkaTopicos() {
    }
}
