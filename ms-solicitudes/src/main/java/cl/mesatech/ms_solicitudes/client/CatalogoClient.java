package cl.mesatech.ms_solicitudes.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import cl.mesatech.ms_solicitudes.exception.CodigosError;
import cl.mesatech.ms_solicitudes.exception.MesaTechException;

/**
 * Consulta la prioridad en ms-catalogo (dueño del dato) al crear una solicitud, para que el
 * evento SOLICITUD_CREADA lleve el nombre y nivel de la prioridad con la que se decide la atención.
 */
@Component
public class CatalogoClient {

    public record PrioridadCatalogo(Long id, String nombre, Integer nivel, boolean activo) {
    }

    private final RestClient restClient;

    public CatalogoClient(@Value("${mesatech.ms-catalogo.url:http://localhost:8082}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public PrioridadCatalogo obtenerPrioridad(Long prioridadId) {
        List<PrioridadCatalogo> prioridades;
        try {
            prioridades = restClient.get().uri("/api/catalogo/prioridades").retrieve()
                    .body(new ParameterizedTypeReference<List<PrioridadCatalogo>>() { });
        } catch (RestClientException ex) {
            throw new MesaTechException(HttpStatus.SERVICE_UNAVAILABLE, CodigosError.CATALOGONODISPONIBLE,
                    "[CatalogoClient.obtenerPrioridad] " + ex.getMessage());
        }
        return (prioridades == null ? List.<PrioridadCatalogo>of() : prioridades).stream()
                .filter(p -> p.id().equals(prioridadId))
                .findFirst()
                .orElseThrow(() -> new MesaTechException(HttpStatus.BAD_REQUEST, CodigosError.PRIORIDADNODISPONIBLE,
                        "[CatalogoClient.obtenerPrioridad] Prioridad inexistente: " + prioridadId));
    }
}
