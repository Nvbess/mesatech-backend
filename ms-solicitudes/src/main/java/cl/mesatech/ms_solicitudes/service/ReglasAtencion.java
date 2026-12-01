package cl.mesatech.ms_solicitudes.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import cl.mesatech.ms_solicitudes.model.EstadoSolicitud;
import cl.mesatech.ms_solicitudes.model.ResultadoSeguimiento;
import cl.mesatech.ms_solicitudes.model.TipoAtencion;

/**
 * Reglas de negocio puras (sin I/O) para que se puedan probar de forma unitaria.
 * - Prioridad alta: el nombre normalizado (sin tildes, espacios ni mayúsculas) está en
 *   app.reglas.prioridades-preferentes (por defecto alta, critica, urgente).
 * - Sale de atención: el nuevo estado es RESUELTA o CERRADA.
 */
@Component
public class ReglasAtencion {

    private final Set<String> prioridadesPreferentes;

    public ReglasAtencion(@Value("${app.reglas.prioridades-preferentes:alta,critica,urgente}") String preferentes) {
        this.prioridadesPreferentes = Arrays.stream(preferentes.split(","))
                .map(ReglasAtencion::normalizar)
                .collect(Collectors.toUnmodifiableSet());
    }

    public TipoAtencion tipoAtencion(String prioridadNombre) {
        return prioridadesPreferentes.contains(normalizar(prioridadNombre))
                ? TipoAtencion.PREFERENTE
                : TipoAtencion.NORMAL;
    }

    public ResultadoSeguimiento resultadoCambio(EstadoSolicitud nuevo) {
        return (nuevo == EstadoSolicitud.RESUELTA || nuevo == EstadoSolicitud.CERRADA)
                ? ResultadoSeguimiento.SALIO_DE_ATENCION
                : ResultadoSeguimiento.EN_SEGUIMIENTO;
    }

    static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
