package cl.mesatech.ms_catalogo.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import cl.mesatech.ms_catalogo.model.ResultadoRevision;

class RevisionPrioridadServiceTest {

    @ParameterizedTest
    @CsvSource({
            "Alta,ALTA,CORRECCION_FORMATO",
            "Muy Alta,muy  alta,CORRECCION_FORMATO",
            "'Alta ',alta,CORRECCION_FORMATO",
            "Alta,Urgente,REQUIERE_REVISION",
            "Critica,Crítica,REQUIERE_REVISION",
            "Media,Media 2,REQUIERE_REVISION"
    })
    void clasificaCambioDeNombre(String anterior, String nuevo, ResultadoRevision esperado) {
        assertThat(RevisionPrioridadService.clasificar(anterior, nuevo)).isEqualTo(esperado);
    }
}
