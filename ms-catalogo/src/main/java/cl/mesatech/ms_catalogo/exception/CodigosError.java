package cl.mesatech.ms_catalogo.exception;

/**
 * Códigos de error de ms-catalogo. Rango ERR-200 a ERR-299.
 * Formato: "EXITO;MENSAJE PARA EL USUARIO;CODIGO".
 */
public final class CodigosError {

    public static final String CATEGORIANOENCONTRADA = "FALSE;La categoría indicada no existe.;ERR-200";
    public static final String PRIORIDADNOENCONTRADA = "FALSE;La prioridad indicada no existe.;ERR-201";
    public static final String DATOSINVALIDOS        = "FALSE;Los datos del catálogo no son válidos.;ERR-202";
    public static final String PUBLICACIONFALLIDA    = "FALSE;La categoría se guardó, pero no se pudo publicar el evento en RabbitMQ.;ERR-203";
    public static final String ERRORINTERNO         = "FALSE;Ocurrió un error inesperado en el servicio de catálogo.;ERR-299";

    private CodigosError() {
    }
}
