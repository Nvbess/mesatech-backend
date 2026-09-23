package cl.mesatech.bff.service;

import cl.mesatech.bff.dto.CambioEstadoRequest;
import cl.mesatech.bff.dto.SolicitudRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SolicitudBffService {

    private final RestClient solicitudesClient;

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LISTA_MAPS =
            new ParameterizedTypeReference<>() {};

    private static final ParameterizedTypeReference<Map<String, Object>> UN_MAP =
            new ParameterizedTypeReference<>() {};

    public List<Map<String, Object>> listarTodas() {
        return solicitudesClient.get()
                .uri("/api/solicitudes")
                .retrieve()
                .body(LISTA_MAPS);
    }

    public List<Map<String, Object>> listarMias(Jwt jwt) {
        String usuario = jwt.getClaimAsString("preferred_username");
        return solicitudesClient.get()
                .uri("/api/solicitudes/mias?usuario={usuario}", usuario)
                .retrieve()
                .body(LISTA_MAPS);
    }

    public Map<String, Object> crear(SolicitudRequest request, Jwt jwt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("titulo", request.titulo());
        body.put("descripcion", request.descripcion());
        body.put("categoriaId", request.categoriaId());
        body.put("prioridadId", request.prioridadId());
        body.put("usuarioSolicitante", jwt.getClaimAsString("preferred_username"));
        body.put("usuarioSolicitanteOid", jwt.getClaimAsString("oid"));
        body.put("usuarioSolicitanteNombre", jwt.getClaimAsString("name"));

        return solicitudesClient.post()
                .uri("/api/solicitudes")
                .body(body)
                .retrieve()
                .body(UN_MAP);
    }

    public Map<String, Object> cambiarEstado(Long id, CambioEstadoRequest request) {
        return solicitudesClient.patch()
                .uri("/api/solicitudes/{id}/estado", id)
                .body(Map.of("estado", request.estado()))
                .retrieve()
                .body(UN_MAP);
    }

    public List<Map<String, Object>> historial(Long id) {
        return solicitudesClient.get()
                .uri("/api/solicitudes/{id}/historial", id)
                .retrieve()
                .body(LISTA_MAPS);
    }

    // API V2
    public Map<String, Object> obtenerDetalleConHistorial(Long id, Jwt jwt) {
        Map<String, Object> solicitud = solicitudesClient.get()
                .uri("/api/solicitudes/{id}", id)
                .retrieve()
                .body(UN_MAP);

        verificarPropietario(solicitud, jwt);

        List<Map<String, Object>> historial = solicitudesClient.get()
                .uri("/api/solicitudes/{id}/historial", id)
                .retrieve()
                .body(LISTA_MAPS);

        return Map.of(
                "solicitud", solicitud,
                "historial", historial
        );
    }

    private void verificarPropietario(Map<String, Object> solicitud, Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        boolean esOperadorOAdmin = roles != null && (roles.contains("OPERADOR") || roles.contains("ADMINISTRADOR"));
        if (esOperadorOAdmin) {
            return;
        }

        String oidSolicitante = String.valueOf(solicitud.get("usuarioSolicitanteOid"));
        String oidUsuarioActual = jwt.getClaimAsString("oid");
        if (!oidSolicitante.equals(oidUsuarioActual)) {
            throw new AccessDeniedException("No tienes permiso para ver esta solicitud.");
        }
    }
}