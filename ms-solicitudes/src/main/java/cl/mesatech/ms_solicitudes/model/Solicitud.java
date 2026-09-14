package cl.mesatech.ms_solicitudes.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "solicitudes")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Solicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, length = 1000)
    private String descripcion;

    @Column(name="id_categoria", nullable = false)
    private Long categoriaId;

    @Column(name="id_prioridad", nullable = false)
    private Long prioridadId;

    @Column(name="usr_solicita", nullable = false, length = 100)
    private String usuarioSolicitante;

    @Column(name="usr_oid", nullable = false, length = 100)
    private String usuarioSolicitanteOid;

    @Column(name="usr_nombre", length = 100)
    private String usuarioSolicitanteNombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSolicitud estado;

    @Column(name="fec_crea", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name="fec_update", nullable = false)
    private LocalDateTime fechaActualizacion;
}