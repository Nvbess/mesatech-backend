package cl.mesatech.ms_solicitudes.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import cl.mesatech.ms_solicitudes.model.EstadoSolicitud;
import cl.mesatech.ms_solicitudes.model.ResultadoSeguimiento;
import cl.mesatech.ms_solicitudes.model.TipoAtencion;

class ReglasAtencionTest {

    private final ReglasAtencion reglas = new ReglasAtencion("alta,critica,urgente");

    @ParameterizedTest
    @CsvSource({"Alta,PREFERENTE", "' ALTA ',PREFERENTE", "Crítica,PREFERENTE", "Media,NORMAL", "Baja,NORMAL", "Muy Alta,NORMAL"})
    void decideTipoDeAtencion(String nombre, TipoAtencion esperado) {
        assertThat(reglas.tipoAtencion(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoSolicitud.class, names = {"RESUELTA", "CERRADA"})
    void resueltaOCerradaSaleDeAtencion(EstadoSolicitud estado) {
        assertThat(reglas.resultadoCambio(estado)).isEqualTo(ResultadoSeguimiento.SALIO_DE_ATENCION);
    }

    @Test
    void otrosCambiosContinuanEnSeguimiento() {
        assertThat(reglas.resultadoCambio(EstadoSolicitud.EN_PROCESO)).isEqualTo(ResultadoSeguimiento.EN_SEGUIMIENTO);
        assertThat(reglas.resultadoCambio(EstadoSolicitud.CANCELADA)).isEqualTo(ResultadoSeguimiento.EN_SEGUIMIENTO);
    }
}
