package com.invenplay.demo.Servicio;

/**
 * La fotografía enviada por el usuario no se puede procesar: no es una
 * imagen compatible, está dañada, supera el límite de tamaño o sus
 * dimensiones son excesivas.
 *
 * <p>El mensaje se muestra tal cual al usuario, por eso está redactado en
 * español y sin detalles internos.</p>
 */
public class ImagenInvalidaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ImagenInvalidaException(String mensaje) {
        super(mensaje);
    }
}
