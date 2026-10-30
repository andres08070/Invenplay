package com.invenplay.demo.Servicio;

/**
 * Utilidades para identificar a la empresa dentro del sistema.
 *
 * En esta versión no existe una tabla "empresas": cada cuenta tiene un NIT
 * único, que es el identificador real de la empresa. Si más adelante se
 * agrega una tabla de empresas, solo hay que cambiar el prefijo aquí.
 */
public final class EmpresaUtil {

    private EmpresaUtil() {
    }

    /**
     * Devuelve el prefijo que se usa para construir el SKU de los productos.
     * Ejemplo: NIT "123.456.789-0" -> "1234567890".
     */
    public static String prefijo(String nit, Integer idUsuario) {
        String limpio = nit == null
                ? ""
                : nit.replaceAll("[^0-9A-Za-z]", "").toUpperCase();

        if (limpio.isBlank()) {
            return "EMP" + (idUsuario != null ? String.format("%03d", idUsuario) : "000");
        }

        return limpio;
    }
}
