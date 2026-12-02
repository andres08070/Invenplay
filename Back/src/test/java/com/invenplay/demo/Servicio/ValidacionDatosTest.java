package com.invenplay.demo.Servicio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Reglas de correo, teléfono, NIT y nombre. */
class ValidacionDatosTest {

    @Test
    void normalizaElCorreo() {
        assertEquals("ana@tienda.com", ValidacionDatos.correo("  ANA@Tienda.COM "));
    }

    @Test
    void rechazaCorreosMalFormados() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.correo("ana@tienda"));          // sin extensión
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.correo("ana..perez@tienda.com")); // punto doble
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.correo("ana perez@tienda.com"));  // espacio
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.correo("ana@-tienda.com"));       // dominio inválido
    }

    @Test
    void rechazaLetrasEnElTelefono() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.telefono("300abc1234"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.telefono("123"));
    }

    @Test
    void aceptaTelefonosReales() {
        assertEquals("+57 324 310 0882", ValidacionDatos.telefono("+57 324 310 0882"));
        assertNull(ValidacionDatos.telefono(""));
    }

    @Test
    void rechazaLetrasEnElNit() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.nit("900ABC123"));
        assertEquals("900123456-7", ValidacionDatos.nit("900123456-7"));
    }

    @Test
    void rechazaDigitosEnUnNombreDePersona() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidacionDatos.nombre("Ana3", "El nombre"));
        assertEquals("María José", ValidacionDatos.nombre("María José", "El nombre"));
    }
}
