package cl.mesatech.ms_catalogo.service;

import java.util.List;

import cl.mesatech.ms_catalogo.model.Categoria;
import cl.mesatech.ms_catalogo.repository.CategoriaRepository;
import lombok.RequiredArgsConstructor;
import cl.mesatech.ms_catalogo.exception.CodigosError;
import cl.mesatech.ms_catalogo.exception.MesaTechException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CategoriaService {
    
    private final CategoriaRepository categoriaRepository;
    
    public List<Categoria> listar() {
        return categoriaRepository.findAll();
    }

    public Categoria crear(Categoria categoria) {
        return categoriaRepository.save(categoria);
    }

    public Categoria actualizar(Long id, Categoria datos) {
        Categoria categoriaExistente = categoriaRepository.findById(id).orElseThrow(() -> new MesaTechException(HttpStatus.NOT_FOUND, CodigosError.CATEGORIANOENCONTRADA, "[CategoriaService.actualizar] Categoría no encontrada con id: " + id));
        categoriaExistente.setNombre(datos.getNombre());
        categoriaExistente.setActivo(datos.isActivo());

        return categoriaRepository.save(categoriaExistente);
    }

    public void eliminar(Long id) {
        Categoria categoriaExistente = categoriaRepository.findById(id).orElseThrow(() -> new MesaTechException(HttpStatus.NOT_FOUND, CodigosError.CATEGORIANOENCONTRADA, "[CategoriaService.eliminar] Categoría no encontrada con id: " + id));
        categoriaRepository.delete(categoriaExistente);
    }
}
