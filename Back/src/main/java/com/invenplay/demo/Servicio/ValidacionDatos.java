package com.invenplay.demo.Servicio;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Validación de los datos de contacto que comparten todos los formularios:
 * correo, teléfono, NIT y nombre.
 *
 * <p>Las reglas son las mismas en el registro público, en el panel de
 * administración y en la creación de locales y vendedores. El navegador
 * valida algo parecido, pero el servidor siempre vuelve a comprobar.</p>
 */
public final class ValidacionDatos {

    /**
     * Correo: sin espacios, sin puntos consecutivos ni al inicio/fin de la
     * parte local, con un dominio y una extensión de al menos dos letras.
     * No se aceptan dominios inventados con caracteres raros.
     */
    private static final Pattern CORREO = Pattern.compile(
            "^[a-z0-9](?:[a-z0-9._%+-]*[a-z0-9])?@"
            + "[a-z0-9](?:[a-z0-9-]*[a-z0-9])?"
            + "(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)*\\.[a-z]{2,}$");

    /** Teléfono: signo +, dígitos, espacios, guiones y paréntesis. */
    private static final Pattern TELEFONO = Pattern.compile("^\\+?[0-9()\\-\\s]{6,20}$");

    /** NIT: empieza en dígito y admite guiones (5 a 20 caracteres). */
    private static final Pattern NIT = Pattern.compile("^[0-9][0-9\\-]{4,19}$");

    /** Nombres: letras, espacios, punto, apóstrofo y guion. */
    private static final Pattern NOMBRE = Pattern.compile("^[\\p{L}][\\p{L} .'\\-]{2,119}$");

    private ValidacionDatos() {
    }

    /** Devuelve el correo normalizado en minúsculas o lanza un error claro. */
    public static String correo(String valor) {

        String correo = texto(valor).toLowerCase(Locale.ROOT);

        if (correo.isEmpty()) {
            throw new IllegalArgumentException("El correo es obligatorio");
        }

        if (correo.length() > 120
                || correo.contains("..")
                || !CORREO.matcher(correo).matches()) {
            throw new IllegalArgumentException("Escribe un correo electrónico válido");
        }

        return correo;
    }

    /** Teléfono opcional: si viene, debe ser un número real. */
    public static String telefono(String valor) {

        String telefono = texto(valor);

        if (telefono.isEmpty()) {
            return null;
        }

        if (!TELEFONO.matcher(telefono).matches()) {
            throw new IllegalArgumentException(
                    "El teléfono solo admite números, espacios, +, - y paréntesis");
        }

        long digitos = telefono.chars().filter(Character::isDigit).count();

        if (digitos < 7 || digitos > 15) {
            throw new IllegalArgumentException(
                    "El teléfono debe tener entre 7 y 15 dígitos");
        }

        return telefono;
    }

    /** NIT obligatorio: dígitos con guiones, entre 5 y 20 caracteres. */
    public static String nit(String valor) {

        String nit = texto(valor);

        if (nit.isEmpty()) {
            throw new IllegalArgumentException("El NIT es obligatorio");
        }

        if (!NIT.matcher(nit).matches()) {
            throw new IllegalArgumentException(
                    "El NIT solo admite números y guiones (5 a 20 caracteres)");
        }

        return nit;
    }

    /** Nombre de persona o empresa: letras, sin dígitos. */
    public static String nombre(String valor, String etiqueta) {

        String nombre = texto(valor);

        if (nombre.length() < 3) {
            throw new IllegalArgumentException(
                    etiqueta + " debe tener al menos 3 caracteres");
        }

        if (nombre.length() > 120 || !NOMBRE.matcher(nombre).matches()) {
            throw new IllegalArgumentException(
                    etiqueta + " solo admite letras, espacios, punto y guion");
        }

        return nombre;
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
