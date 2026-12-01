package com.invenplay.demo.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El cifrado de las llaves de la pasarela: ida y vuelta, y que un cambio de
 * contraseña de la base no permita leer lo guardado.
 */
class CifradorSecretosTest {

    @Test
    void cifraYDescifraConLaMismaContrasena() {

        CifradorSecretos cifrador = new CifradorSecretos("clave-de-la-base-123");

        String cifrado = cifrador.cifrar("pub_test_Kw4aC0rZVgLZQn209NbEKPuXLzBD28Zx");

        assertTrue(CifradorSecretos.estaCifrado(cifrado));
        assertNotEquals("pub_test_Kw4aC0rZVgLZQn209NbEKPuXLzBD28Zx", cifrado);

        assertEquals("pub_test_Kw4aC0rZVgLZQn209NbEKPuXLzBD28Zx",
                cifrador.descifrar(cifrado));
    }

    @Test
    void dosCifradosDelMismoValorSonDistintos() {

        CifradorSecretos cifrador = new CifradorSecretos("clave-de-la-base-123");

        String uno = cifrador.cifrar("test_integrity_abc");
        String dos = cifrador.cifrar("test_integrity_abc");

        assertNotEquals(uno, dos, "Cada cifrado usa un IV nuevo");
        assertEquals("test_integrity_abc", cifrador.descifrar(uno));
        assertEquals("test_integrity_abc", cifrador.descifrar(dos));
    }

    @Test
    void otraContrasenaNoPuedeDescifrar() {

        CifradorSecretos original = new CifradorSecretos("clave-vieja");
        CifradorSecretos nuevo = new CifradorSecretos("clave-nueva");

        String cifrado = original.cifrar("test_events_secreto");

        assertNull(nuevo.descifrar(cifrado));
    }

    @Test
    void unValorManipuladoNoSeDescifra() {

        CifradorSecretos cifrador = new CifradorSecretos("clave-de-la-base-123");

        String cifrado = cifrador.cifrar("secreto");
        String manipulado = cifrado.substring(0, cifrado.length() - 2) + "AA";

        assertNull(cifrador.descifrar(manipulado));
    }

    @Test
    void sinContrasenaDeBaseNoCifraYDejaPasarElValor() {

        CifradorSecretos cifrador = new CifradorSecretos("");

        assertFalse(cifrador.disponible());
        assertEquals("valor", cifrador.cifrar("valor"));
        assertEquals("valor", cifrador.descifrar("valor"));
    }
}
