package cl.mesatech.bff.service;

import cl.mesatech.bff.dto.CategoriaRequest;
import cl.mesatech.bff.dto.PrioridadRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CatalogoBffService {

    private final RestClient catalogoClient;

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LISTA_MAPS =
            new ParameterizedTypeReference<>() {};

    private static final ParameterizedTypeReference<Map<String, Object>> UN_MAP =
            new ParameterizedTypeReference<>() {};

    // Categorías
    public List<Map<String, Object>> listarCategorias() {
        return catalogoClient.get()
                .uri("/api/catalogo/categorias")
                .retrieve()
                .body(LISTA_MAPS);
    }

    public Map<String, Object> crearCategoria(CategoriaRequest request) {
        return catalogoClient.post()
                .uri("/api/catalogo/categorias")
                .body(request)
                .retrieve()
                .body(UN_MAP);
    }

    public Map<String, Object> actualizarCategoria(Long id, CategoriaRequest request) {
        return catalogoClient.put()
                .uri("/api/catalogo/categorias/{id}", id)
                .body(request)
                .retrieve()
                .body(UN_MAP);
    }

    public void eliminarCategoria(Long id) {
        catalogoClient.delete()
                .uri("/api/catalogo/categorias/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }

    // Prioridades
    public List<Map<String, Object>> listarPrioridades() {
        return catalogoClient.get()
                .uri("/api/catalogo/prioridades")
                .retrieve()
                .body(LISTA_MAPS);
    }

    public Map<String, Object> crearPrioridad(PrioridadRequest request) {
        return catalogoClient.post()
                .uri("/api/catalogo/prioridades")
                .body(request)
                .retrieve()
                .body(UN_MAP);
    }

    public Map<String, Object> actualizarPrioridad(Long id, PrioridadRequest request) {
        return catalogoClient.put()
                .uri("/api/catalogo/prioridades/{id}", id)
                .body(request)
                .retrieve()
                .body(UN_MAP);
    }

    public void eliminarPrioridad(Long id) {
        catalogoClient.delete()
                .uri("/api/catalogo/prioridades/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }
}