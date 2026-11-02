package com.invenplay.demo.Servicio;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContrasenaServicioTest {

    private final ContrasenaServicio servicio = new ContrasenaServicio();

    @Test
    void generaHashYValidaLaContrasena() {
        String hash = servicio.hashear("ClaveSegura123");

        assertNotEquals("ClaveSegura123", hash);
        assertTrue(servicio.esHash(hash));
        assertTrue(servicio.coincide("ClaveSegura123", hash));
        assertFalse(servicio.coincide("OtraClave", hash));
    }

    @Test
    void aceptaRegistrosAntiguosEnTextoPlano() {
        assertFalse(servicio.esHash("ClaveAntigua"));
        assertTrue(servicio.coincide("ClaveAntigua", "ClaveAntigua"));
        assertFalse(servicio.coincide("Incorrecta", "ClaveAntigua"));
    }
}
