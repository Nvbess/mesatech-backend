package cl.mesatech.ms_solicitudes.service;

import cl.mesatech.ms_solicitudes.exception.CodigosError;
import cl.mesatech.ms_solicitudes.exception.MesaTechException;
import cl.mesatech.ms_solicitudes.model.EstadoSolicitud;
import cl.mesatech.ms_solicitudes.model.HistorialEstado;
import cl.mesatech.ms_solicitudes.model.Solicitud;
import cl.mesatech.ms_solicitudes.repository.HistorialRepository;
import cl.mesatech.ms_solicitudes.repository.SolicitudRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SolicitudServiceTest {

    @Mock
    private SolicitudRepository solicitudRepository;

    @Mock
    private HistorialRepository historialRepository;

    @Mock
    private CategoriaLocalService categoriaLocalService;

    @Mock
    private cl.mesatech.ms_solicitudes.client.CatalogoClient catalogoClient;

    @Mock
    private cl.mesatech.ms_solicitudes.kafka.EventoProducer eventoProducer;

    @InjectMocks
    private SolicitudService solicitudService;

    private void dadaSolicitudEnEstado(EstadoSolicitud estado) {
        Solicitud solicitud = Solicitud.builder().id(1L).estado(estado).build();
        when(solicitudRepository.findById(1L)).thenReturn(Optional.of(solicitud));
    }

    @Test
    void crearAsignaEstadoCreadaYFechas() {
        when(categoriaLocalService.existe(5L)).thenReturn(true);
        when(catalogoClient.obtenerPrioridad(2L))
                .thenReturn(new cl.mesatech.ms_solicitudes.client.CatalogoClient.PrioridadCatalogo(2L, "Alta", 3, true));
        when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> {
            Solicitud s = inv.getArgument(0);
            s.setId(10L);
            return s;
        });

        Solicitud creada = solicitudService.crear(Solicitud.builder().titulo("Impresora").categoriaId(5L).prioridadId(2L).build());

        verify(eventoProducer).publicarTrasCommit(org.mockito.ArgumentMatchers.eq("mesatech.solicitud.creada"),
                org.mockito.ArgumentMatchers.eq("10"), any(), any());

        assertThat(creada.getEstado()).isEqualTo(EstadoSolicitud.CREADA);
        assertThat(creada.getFechaCreacion()).isNotNull();
        assertThat(creada.getFechaActualizacion()).isNotNull();
    }

    @Test
    void noPermiteResolverSiNoEstaEnProceso() {
        dadaSolicitudEnEstado(EstadoSolicitud.ASIGNADA);

        assertThatThrownBy(() -> solicitudService.cambiarEstado(1L, EstadoSolicitud.RESUELTA))
                .isInstanceOf(MesaTechException.class)
                .extracting("codigoError").isEqualTo(CodigosError.RESOLVERSINPROCESO);

        verify(solicitudRepository, never()).save(any());
        verify(historialRepository, never()).save(any());
    }

    @Test
    void resolverDesdeEnProcesoGuardaHistorial() {
        dadaSolicitudEnEstado(EstadoSolicitud.EN_PROCESO);
        when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

        Solicitud resultado = solicitudService.cambiarEstado(1L, EstadoSolicitud.RESUELTA);

        assertThat(resultado.getEstado()).isEqualTo(EstadoSolicitud.RESUELTA);

        ArgumentCaptor<HistorialEstado> historial = ArgumentCaptor.forClass(HistorialEstado.class);
        verify(historialRepository).save(historial.capture());
        assertThat(historial.getValue().getEstadoAnterior()).isEqualTo(EstadoSolicitud.EN_PROCESO);
        assertThat(historial.getValue().getEstadoNuevo()).isEqualTo(EstadoSolicitud.RESUELTA);
    }

    @ParameterizedTest
    @CsvSource({
            "CREADA, ASIGNADA",
            "ASIGNADA, EN_PROCESO",
            "EN_PROCESO, RESUELTA",
            "RESUELTA, CERRADA",
            "CREADA, CANCELADA",
            "EN_PROCESO, CANCELADA",
            "RESUELTA, CANCELADA"
    })
    void permiteTransicionesValidas(EstadoSolicitud actual, EstadoSolicitud nuevo) {
        dadaSolicitudEnEstado(actual);
        when(solicitudRepository.save(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(solicitudService.cambiarEstado(1L, nuevo).getEstado()).isEqualTo(nuevo);
    }

    @ParameterizedTest
    @CsvSource({
            // Estados terminales
            "CERRADA, CANCELADA, SOLICITUDCERRADA",
            "CERRADA, CERRADA, SOLICITUDCERRADA",
            "CANCELADA, ASIGNADA, SOLICITUDCANCELADA",
            "CANCELADA, CANCELADA, SOLICITUDCANCELADA",
            // Mismo estado
            "ASIGNADA, ASIGNADA, MISMOESTADO",
            // RESUELTA solo desde EN_PROCESO
            "CREADA, RESUELTA, RESOLVERSINPROCESO",
            "ASIGNADA, RESUELTA, RESOLVERSINPROCESO",
            // CERRADA solo desde RESUELTA
            "CREADA, CERRADA, CERRARSINRESOLVER",
            "EN_PROCESO, CERRADA, CERRARSINRESOLVER",
            // Retroceso
            "EN_PROCESO, ASIGNADA, RETROCESOESTADO",
            "RESUELTA, EN_PROCESO, RETROCESOESTADO",
            "ASIGNADA, CREADA, RETROCESOESTADO",
            // Saltos de más de un paso
            "CREADA, EN_PROCESO, SALTOESTADO"
    })
    void rechazaTransicionesInvalidasConSuCodigo(EstadoSolicitud actual, EstadoSolicitud nuevo, String constante)
            throws Exception {
        dadaSolicitudEnEstado(actual);
        String codigoEsperado = (String) CodigosError.class.getField(constante).get(null);

        assertThatThrownBy(() -> solicitudService.cambiarEstado(1L, nuevo))
                .isInstanceOf(MesaTechException.class)
                .extracting("codigoError").isEqualTo(codigoEsperado);
    }

    @Test
    void cambiarEstadoDeSolicitudInexistenteLanzaNoEncontrada() {
        when(solicitudRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> solicitudService.cambiarEstado(99L, EstadoSolicitud.ASIGNADA))
                .isInstanceOf(MesaTechException.class)
                .extracting("codigoError").isEqualTo(CodigosError.SOLICITUDNOENCONTRADA);
    }
}
