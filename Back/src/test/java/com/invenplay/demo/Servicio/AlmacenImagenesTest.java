package com.invenplay.demo.Servicio;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del almacenamiento en disco de las fotografías: separación por
 * empresa y local, nombres únicos y rechazo de rutas manipuladas.
 */
class AlmacenImagenesTest {

    @TempDir
    Path temporal;

    private AlmacenImagenes almacen;

    @BeforeEach
    void preparar() {
        almacen = new AlmacenImagenes(temporal.toString());
        almacen.prepararDirectorio();
    }

    @Test
    void guardaSeparandoPorEmpresaYLocalYLeeLoMismo() {

        byte[] contenido = "webp-de-prueba".getBytes(StandardCharsets.UTF_8);

        String clave = almacen.guardar(7, 21, contenido);

        assertTrue(clave.matches("7/21/[0-9a-f]{32}\\.webp"), clave);
        assertTrue(Files.isRegularFile(temporal.resolve(clave)));
        assertEquals(1, temporal.resolve("7/21").toFile().listFiles().length);

        Optional<byte[]> leido = almacen.leer(clave);
        assertTrue(leido.isPresent());
        assertArrayEquals(contenido, leido.get());
    }

    @Test
    void generaNombresUnicosAunqueElContenidoSeRepita() {

        byte[] contenido = "misma-imagen".getBytes(StandardCharsets.UTF_8);

        String primera = almacen.guardar(1, 2, contenido);
        String segunda = almacen.guardar(1, 2, contenido);

        assertNotEquals(primera, segunda);
        assertTrue(almacen.existe(primera));
        assertTrue(almacen.existe(segunda));
    }

    @Test
    void eliminaElArchivoYNoFallaSiYaNoExiste() {

        String clave = almacen.guardar(1, 2, new byte[]{1, 2, 3});

        assertTrue(almacen.eliminar(clave));
        assertFalse(almacen.existe(clave));
        assertFalse(almacen.eliminar(clave));
    }

    @Test
    void devuelveVacioSiElArchivoNoExiste() {
        assertEquals(Optional.empty(), almacen.leer("1/2/" + "a".repeat(32) + ".webp"));
    }

    @Test
    void rechazaRutasManipuladas() {

        assertNull(almacen.rutaSegura("../pom.xml"));
        assertNull(almacen.rutaSegura("1/2/../../../etc/passwd"));
        assertNull(almacen.rutaSegura("1/2/" + "a".repeat(32) + ".jpg"));
        assertNull(almacen.rutaSegura("/etc/passwd"));
        assertNull(almacen.rutaSegura("1/2/" + "a".repeat(32) + ".webp/../../x"));
        assertNull(almacen.rutaSegura(null));
        assertNull(almacen.rutaSegura(""));

        assertFalse(almacen.eliminar("../../pom.xml"));
        assertEquals(Optional.empty(), almacen.leer("../pom.xml"));
    }

    @Test
    void noPermiteEscribirFueraDelDirectorioBase() {
        // Los ids no se aceptan negativos y la ruta se normaliza.
        String clave = almacen.guardar(null, null, new byte[]{9});
        assertTrue(clave.startsWith("0/0/"));
        assertTrue(Files.isRegularFile(temporal.resolve(clave)));
    }

    @Test
    void rechazaContenidoVacio() {
        assertThrows(AlmacenamientoImagenException.class,
                () -> almacen.guardar(1, 2, new byte[0]));
    }

    @Test
    void creaLasCarpetasQueFaltan() {
        String clave = almacen.guardar(123, 456, new byte[]{4, 5, 6});

        assertTrue(Files.isDirectory(temporal.resolve("123")));
        assertTrue(Files.isDirectory(temporal.resolve("123/456")));
        assertTrue(Files.isRegularFile(temporal.resolve(clave)));
    }

    @Test
    void noDejaArchivosTemporales() throws Exception {

        almacen.guardar(1, 2, new byte[]{7});

        try (Stream<Path> archivos = Files.list(temporal.resolve("1/2"))) {
            assertEquals(1, archivos.count(), "Solo debe quedar el .webp definitivo");
        }
    }
}
