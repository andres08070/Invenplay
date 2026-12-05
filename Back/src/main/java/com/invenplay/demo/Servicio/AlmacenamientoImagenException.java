package com.invenplay.demo.Servicio;

/**
 * Fallo del lado del servidor al guardar (o codificar) una fotografía ya
 * validada. No se debe mostrar el detalle interno al usuario.
 */
public class AlmacenamientoImagenException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AlmacenamientoImagenException(String mensaje) {
        super(mensaje);
    }

    public AlmacenamientoImagenException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
