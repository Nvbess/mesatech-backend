package cl.mesatech.ms_solicitudes.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "categorias_locales")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoriaLocal {

    @Id
    @Column(name = "categoria_id")
    private Long categoriaId;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "fecha_evento")
    private Instant fechaEvento;

    @Column(name = "recibida_en", nullable = false)
    private Instant recibidaEn;
}
