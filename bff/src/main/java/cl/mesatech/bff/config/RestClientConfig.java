package cl.mesatech.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient catalogoClient(@Value("${mesatech.ms-catalogo.url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }

    @Bean
    public RestClient solicitudesClient(@Value("${mesatech.ms-solicitudes.url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }
}