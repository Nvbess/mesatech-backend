package cl.mesatech.bff.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Configuration
public class SecurityConfig {

    @Value("${mesatech.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
            .requestMatchers("/public/**").permitAll()
            .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()

            // Solicitudes
            // V1
            .requestMatchers(HttpMethod.POST, "/v1/solicitudes").access(conScope("CLIENTE", "OPERADOR", "ADMINISTRADOR"))
            .requestMatchers(HttpMethod.GET, "/v1/solicitudes/mias").access(conScope("CLIENTE", "OPERADOR", "ADMINISTRADOR"))
            .requestMatchers(HttpMethod.GET, "/v1/solicitudes/{id}/historial").access(conScope("CLIENTE", "OPERADOR", "ADMINISTRADOR"))
            .requestMatchers(HttpMethod.GET, "/v1/solicitudes").access(conScope("OPERADOR", "ADMINISTRADOR"))
            .requestMatchers(HttpMethod.PATCH, "/v1/solicitudes/*/estado").access(conScope("OPERADOR", "ADMINISTRADOR"))
            // V2
            .requestMatchers(HttpMethod.GET, "/v2/solicitudes/{id}").access(conScope("CLIENTE", "OPERADOR", "ADMINISTRADOR"))

            // Catalogo
            .requestMatchers(HttpMethod.GET, "/v1/catalogo/**").access(conScope("CLIENTE", "OPERADOR", "ADMINISTRADOR"))
            .requestMatchers(HttpMethod.POST, "/v1/catalogo/**").access(conScope("ADMINISTRADOR"))
            .requestMatchers(HttpMethod.PUT, "/v1/catalogo/**").access(conScope("ADMINISTRADOR"))
            .requestMatchers(HttpMethod.DELETE, "/v1/catalogo/**").access(conScope("ADMINISTRADOR"))

            .requestMatchers("/api/**").authenticated()

            .anyRequest().denyAll()
        )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())
            ));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setMaxAge(300L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private AuthorizationManager<RequestAuthorizationContext> conScope(String... roles) {
        return AuthorizationManagers.allOf(
                AuthorityAuthorizationManager.hasAuthority("SCOPE_access_mesatech"),
                AuthorityAuthorizationManager.hasAnyAuthority(roles)
        );
    }

    private Converter<Jwt, ? extends AbstractAuthenticationToken> jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::extraerAuthorities);
        return converter;
    }

    private Collection<GrantedAuthority> extraerAuthorities(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        Stream<GrantedAuthority> authoritiesRoles = roles == null
                ? Stream.empty()
                : roles.stream().map(SimpleGrantedAuthority::new);

        Stream<GrantedAuthority> authoritiesScope =
                new JwtGrantedAuthoritiesConverter().convert(jwt).stream();

        return Stream.concat(authoritiesRoles, authoritiesScope).collect(Collectors.toList());
    }
}