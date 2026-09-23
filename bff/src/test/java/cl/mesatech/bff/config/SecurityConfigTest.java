package cl.mesatech.bff.config;

import cl.mesatech.bff.controller.CatalogoBffController;
import cl.mesatech.bff.controller.SolicitudBffController;
import cl.mesatech.bff.exception.GlobalExceptionHandler;
import cl.mesatech.bff.exception.ManejadorErroresSeguridad;
import cl.mesatech.bff.service.CatalogoBffService;
import cl.mesatech.bff.service.SolicitudBffService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@WebMvcTest(controllers = {SolicitudBffController.class, CatalogoBffController.class})
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "ENTRA_ISSUER_URI=https://issuer.test",
        "ENTRA_AUDIENCE=api-test"
})
class SecurityConfigTest {

    private static final String SCOPE = "SCOPE_access_mesatech";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SolicitudBffService solicitudService;

    @MockitoBean
    private CatalogoBffService catalogoService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor usuario(String... authorities) {
        return jwt().authorities(List.of(authorities).stream().<GrantedAuthority>map(SimpleGrantedAuthority::new).toList());
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mockMvc.perform(get("/v1/solicitudes/mias"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.exito").value(false))
                .andExpect(jsonPath("$.codigo").value("ERR-002"));
    }

    @Test
    void clientePuedeVerSusSolicitudes() throws Exception {
        when(solicitudService.listarMias(any())).thenReturn(List.of());

        mockMvc.perform(get("/v1/solicitudes/mias").with(usuario(SCOPE, "CLIENTE")))
                .andExpect(status().isOk());
    }

    @Test
    void clienteNoPuedeVerTodasLasSolicitudes() throws Exception {
        mockMvc.perform(get("/v1/solicitudes").with(usuario(SCOPE, "CLIENTE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ERR-003"))
                .andExpect(jsonPath("$.mensaje").value("No tiene permisos para realizar esta operación."));
    }

    @Test
    void operadorPuedeVerTodasLasSolicitudes() throws Exception {
        when(solicitudService.listarTodas()).thenReturn(List.of());

        mockMvc.perform(get("/v1/solicitudes").with(usuario(SCOPE, "OPERADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void clienteNoPuedeCambiarEstado() throws Exception {
        mockMvc.perform(patch("/v1/solicitudes/1/estado").with(usuario(SCOPE, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"ASIGNADA\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorNoPuedeGestionarCatalogo() throws Exception {
        mockMvc.perform(post("/v1/catalogo/categorias").with(usuario(SCOPE, "OPERADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Redes\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorPuedeGestionarCatalogo() throws Exception {
        mockMvc.perform(post("/v1/catalogo/categorias").with(usuario(SCOPE, "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Redes\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void rolSinScopeEsRechazado() throws Exception {
        mockMvc.perform(get("/v1/solicitudes").with(usuario("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void datosInvalidosRespondenErr005() throws Exception {
        mockMvc.perform(post("/v1/solicitudes").with(usuario(SCOPE, "CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ERR-005"));
    }
}
