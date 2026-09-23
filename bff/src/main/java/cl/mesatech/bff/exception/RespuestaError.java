package cl.mesatech.bff.exception;

/**
 * Cuerpo JSON estándar de error: {"exito": false, "mensaje": "...", "codigo": "ERR-xxx"}.
 */
public record RespuestaError(boolean exito, String mensaje, String codigo) {

    public static RespuestaError de(String codigoError) {
        String[] partes = codigoError.split(";", 3);
        return new RespuestaError(Boolean.parseBoolean(partes[0]), partes[1], partes[2]);
    }
}
