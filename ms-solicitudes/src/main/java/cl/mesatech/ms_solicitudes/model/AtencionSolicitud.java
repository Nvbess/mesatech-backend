package cl.mesatech.ms_solicitudes.model;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Resultado del consumo de mesatech.solicitud.creada: tipo de atención asignado a la solicitud. */
@Entity
@Table(name = "atencion_solicitud")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AtencionSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "id_solicitud", nullable = false)
    private Long solicitudId;

    @Column(name = "id_prioridad", nullable = false)
    private Long prioridadId;

    @Column(name = "prioridad_nombre", nullable = false, length = 100)
    private String prioridadNombre;

    @Column(name = "prioridad_nivel", nullable = false)
    private Integer prioridadNivel;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_atencion", nullable = false, length = 20)
    private TipoAtencion tipoAtencion;

    @Column(name = "ocurrido_en", nullable = false)
    private Instant ocurridoEn;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    @Column(name = "kafka_particion", nullable = false)
    private Integer particion;

    @Column(name = "kafka_offset", nullable = false)
    private Long offset;
}
