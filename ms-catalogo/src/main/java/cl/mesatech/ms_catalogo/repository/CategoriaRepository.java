package cl.mesatech.ms_catalogo.repository;

import cl.mesatech.ms_catalogo.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    
}
