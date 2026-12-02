package com.invenplay.demo.Servicio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reglas de contraseña compartidas por todos los accesos. */
class PoliticaContrasenaTest {

    @Test
    void aceptaUnaContrasenaConLetrasYNumeros() {
        assertTrue(PoliticaContrasena.cumple("Clave2026"));
        assertTrue(PoliticaContrasena.cumple("miTienda79"));
    }

    @Test
    void rechazaSoloNumeros() {
        assertFalse(PoliticaContrasena.cumple("12345678"));
        assertThrows(IllegalArgumentException.class,
                () -> PoliticaContrasena.validar("1234567890"));
    }

    @Test
    void rechazaSoloLetras() {
        assertFalse(PoliticaContrasena.cumple("abcdefghij"));
    }

    @Test
    void rechazaCorta() {
        assertFalse(PoliticaContrasena.cumple("abc123"));
    }

    @Test
    void rechazaConEspacios() {
        assertFalse(PoliticaContrasena.cumple("Clave 2026"));
    }

    @Test
    void rechazaVacia() {
        assertFalse(PoliticaContrasena.cumple(""));
        assertFalse(PoliticaContrasena.cumple(null));
    }
}
