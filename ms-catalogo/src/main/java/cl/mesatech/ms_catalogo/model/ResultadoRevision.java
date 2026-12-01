package cl.mesatech.ms_catalogo.model;

public enum ResultadoRevision {
    /** El nombre cambió más allá de mayúsculas o espacios: el responsable del catálogo debe revisarlo. */
    REQUIERE_REVISION,
    /** Solo cambiaron mayúsculas y/o espacios. */
    CORRECCION_FORMATO
}
