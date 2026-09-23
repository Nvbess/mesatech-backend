package cl.mesatech.bff.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Errores que Spring Security rechaza antes de llegar a los controladores (401 y 403),
 * respondidos con el mismo formato que {@link GlobalExceptionHandler}.
 */
@Component
public class ManejadorErroresSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException ex) throws IOException {
        String codigoError = CodigosError.NOAUTENTICADO;
        if (ex instanceof InvalidBearerTokenException) {
            boolean expirado = ex.getMessage() != null && ex.getMessage().contains("expired");
            codigoError = expirado ? CodigosError.SESIONEXPIRADA : CodigosError.TOKENINVALIDO;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        escribir(response, HttpStatus.UNAUTHORIZED, codigoError);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {
        escribir(response, HttpStatus.FORBIDDEN, CodigosError.SINPERMISOS);
    }

    private void escribir(HttpServletResponse response, HttpStatus status, String codigoError) throws IOException {
        RespuestaError error = RespuestaError.de(codigoError);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(String.format("{\"exito\":%s,\"mensaje\":\"%s\",\"codigo\":\"%s\"}",
                error.exito(), error.mensaje(), error.codigo()));
    }
}
