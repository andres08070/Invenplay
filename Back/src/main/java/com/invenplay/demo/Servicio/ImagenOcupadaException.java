package com.invenplay.demo.Servicio;

/**
 * El servidor está procesando ya el número máximo de fotografías en
 * paralelo. Se responde con un error temporal para que el usuario reintente
 * en lugar de agotar la memoria del VPS.
 */
public class ImagenOcupadaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ImagenOcupadaException(String mensaje) {
        super(mensaje);
    }
}
