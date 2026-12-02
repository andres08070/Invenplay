package com.invenplay.demo.Servicio;

/**
 * Reglas de contraseña que comparten todos los accesos: registro público,
 * creación de usuarios desde el panel, locales/vendedores y cambio de
 * contraseña.
 *
 * <p>No basta con una longitud mínima: una contraseña de solo números se
 * adivina en segundos. Se exige al menos una letra y un número.</p>
 */
public final class PoliticaContrasena {

    public static final int MINIMA = 8;
    public static final int MAXIMA = 72;

    /** Texto que se muestra al usuario en las pantallas de alta. */
    public static final String AYUDA =
            "Mínimo " + MINIMA + " caracteres, con al menos una letra y un número.";

    private PoliticaContrasena() {
    }

    /**
     * Valida la contraseña y lanza un mensaje listo para mostrar en pantalla.
     */
    public static void validar(String contrasena) {

        if (contrasena == null || contrasena.isBlank()) {
            throw new IllegalArgumentException("La contraseña es obligatoria");
        }

        String valor = contrasena.trim();

        if (valor.length() < MINIMA) {
            throw new IllegalArgumentException(
                    "La contraseña debe tener al menos " + MINIMA + " caracteres");
        }

        if (valor.length() > MAXIMA) {
            throw new IllegalArgumentException(
                    "La contraseña no puede superar " + MAXIMA + " caracteres");
        }

        if (valor.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException(
                    "La contraseña no puede tener espacios");
        }

        boolean tieneLetra = valor.chars().anyMatch(Character::isLetter);
        boolean tieneNumero = valor.chars().anyMatch(Character::isDigit);

        if (!tieneLetra || !tieneNumero) {
            throw new IllegalArgumentException(
                    "La contraseña debe incluir al menos una letra y un número");
        }
    }

    /** Indica si cumple, sin lanzar excepción (para el frontend o pruebas). */
    public static boolean cumple(String contrasena) {
        try {
            validar(contrasena);
            return true;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }
}
