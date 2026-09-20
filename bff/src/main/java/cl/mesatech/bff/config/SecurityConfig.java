package cl.mesatech.bff.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
            .requestMatchers("/public/**").permitAll()

            // Solicitudes
            // V1
            .requestMatchers(HttpMethod.POST, "/v1/solicitudes").hasAnyAuthority("CLIENTE", "OPERADOR", "ADMINISTRADOR")
            .requestMatchers(HttpMethod.GET, "/v1/solicitudes/mias").hasAnyAuthority("CLIENTE", "OPERADOR", "ADMINISTRADOR")
            .requestMatchers(HttpMethod.GET, "/v1/solicitudes/{id}/historial").hasAnyAuthority("CLIENTE", "OPERADOR", "ADMINISTRADOR")
            .requestMatchers(HttpMethod.GET, "/v1/solicitudes").hasAnyAuthority("OPERADOR", "ADMINISTRADOR")
            .requestMatchers(HttpMethod.PATCH, "/v1/solicitudes/*/estado").hasAnyAuthority("OPERADOR", "ADMINISTRADOR")
            // V2
            .requestMatchers(HttpMethod.GET, "/v2/solicitudes/{id}").hasAnyAuthority("CLIENTE", "OPERADOR", "ADMINISTRADOR")

            // Catalogo
            .requestMatchers(HttpMethod.GET, "/v1/catalogo/**").hasAnyAuthority("CLIENTE", "OPERADOR", "ADMINISTRADOR")
            .requestMatchers(HttpMethod.POST, "/v1/catalogo/**").hasAuthority("ADMINISTRADOR")
            .requestMatchers(HttpMethod.PUT, "/v1/catalogo/**").hasAuthority("ADMINISTRADOR")
            .requestMatchers(HttpMethod.DELETE, "/v1/catalogo/**").hasAuthority("ADMINISTRADOR")

            .requestMatchers("/api/**").authenticated()

            .anyRequest().denyAll()
        )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())
            ));

        return http.build();
    }

    private Converter<Jwt, ? extends AbstractAuthenticationToken> jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::extraerAuthorities);
        return converter;
    }

    private Collection<GrantedAuthority> extraerAuthorities(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null) {
            return List.of();
        }
        return roles.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
    }
}