package cl.mesatech.ms_catalogo.model;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Resultado del consumo de mesatech.prioridad.renombrada en el RDS de ms-catalogo. */
@Entity
@Table(name = "revision_prioridad")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevisionPrioridad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "id_prioridad", nullable = false)
    private Long prioridadId;

    @Column(name = "nombre_anterior", nullable = false, length = 100)
    private String nombreAnterior;

    @Column(name = "nombre_nuevo", nullable = false, length = 100)
    private String nombreNuevo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ResultadoRevision resultado;

    @Column(name = "ocurrido_en", nullable = false)
    private Instant ocurridoEn;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    @Column(name = "kafka_particion", nullable = false)
    private Integer particion;

    @Column(name = "kafka_offset", nullable = false)
    private Long offset;
}
