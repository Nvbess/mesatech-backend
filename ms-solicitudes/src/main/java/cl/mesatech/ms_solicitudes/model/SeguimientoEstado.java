package cl.mesatech.ms_solicitudes.model;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Historial de seguimiento generado al consumir mesatech.solicitud.estado. */
@Entity
@Table(name = "seguimiento_estado")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SeguimientoEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "id_solicitud", nullable = false)
    private Long solicitudId;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_anterior", nullable = false, length = 20)
    private EstadoSolicitud estadoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_nuevo", nullable = false, length = 20)
    private EstadoSolicitud estadoNuevo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResultadoSeguimiento resultado;

    @Column(name = "ocurrido_en", nullable = false)
    private Instant ocurridoEn;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    @Column(name = "kafka_particion", nullable = false)
    private Integer particion;

    @Column(name = "kafka_offset", nullable = false)
    private Long offset;
}
