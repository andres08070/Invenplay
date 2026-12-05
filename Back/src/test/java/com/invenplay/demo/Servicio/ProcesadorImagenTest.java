package com.invenplay.demo.Servicio;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del procesamiento de fotografías de producto.
 *
 * <p>No necesitan base de datos ni contexto de Spring: comprueban
 * directamente que el archivo generado sea WebP de verdad, que se
 * redimensione sin deformar y que se rechacen los archivos no válidos.</p>
 */
class ProcesadorImagenTest {

    private static final long MAX_BYTES = 15L * 1024 * 1024;

    private ProcesadorImagen procesador;

    @BeforeEach
    void preparar() {
        procesador = new ProcesadorImagen(MAX_BYTES, 800, 800, 0.78, 40_000_000, 2);
        procesador.comprobarCodificadorWebp();
        assertTrue(procesador.isWebpDisponible(),
                "El escritor WebP debe estar disponible para probar la compresión");
    }

    // ------------------------------------------------------------------
    // Conversión y redimensionado
    // ------------------------------------------------------------------

    @Test
    void convierteJpegAWebPYRedimensionaProporcionalmente() throws IOException {

        BufferedImage original = fotoDegradada(2400, 1600);
        byte[] jpeg = aJpeg(original, 0.95f);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(jpeg);

        assertEsWebp(resultado.bytes());
        assertEquals(ProcesadorImagen.Formato.JPEG, resultado.formatoEntrada());

        // 2400x1600 -> 800x533 (misma proporción, sin deformar)
        assertEquals(800, resultado.ancho());
        assertEquals(533, resultado.alto());
        assertTrue(resultado.bytesFinales() < resultado.bytesOriginales(),
                "El WebP debe ocupar menos que el JPEG original");

        BufferedImage releida = ImageIO.read(new ByteArrayInputStream(resultado.bytes()));
        assertNotNull(releida);
        assertEquals(800, releida.getWidth());
        assertEquals(533, releida.getHeight());
    }

    @Test
    void respetaElLimiteCuandoLaFotoEsVertical() throws IOException {

        BufferedImage original = fotoDegradada(1200, 3600);
        byte[] jpeg = aJpeg(original, 0.9f);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(jpeg);

        assertEsWebp(resultado.bytes());
        assertEquals(267, resultado.ancho()); // 1200 * 800/3600 = 266.6
        assertEquals(800, resultado.alto());
    }

    @Test
    void aceptaPngYConvierteAWebP() throws IOException {

        BufferedImage original = new BufferedImage(1600, 900, BufferedImage.TYPE_INT_RGB);
        pintarDegradado(original);
        byte[] png = aPng(original);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(png);

        assertEsWebp(resultado.bytes());
        assertEquals(ProcesadorImagen.Formato.PNG, resultado.formatoEntrada());
        assertEquals(800, resultado.ancho());
        assertEquals(450, resultado.alto());
    }

    @Test
    void aceptaWebpDeEntradaYLoVuelveAComprimir() throws IOException {

        BufferedImage original = fotoDegradada(1200, 1200);
        byte[] webp = aWebp(original, 0.9f);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(webp);

        assertEsWebp(resultado.bytes());
        assertEquals(ProcesadorImagen.Formato.WEBP, resultado.formatoEntrada());
        assertEquals(800, resultado.ancho());
        assertEquals(800, resultado.alto());
    }

    @Test
    void noAmpliaFotografiasPequenas() throws IOException {

        BufferedImage original = fotoDegradada(120, 90);
        byte[] jpeg = aJpeg(original, 0.9f);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(jpeg);

        assertEquals(120, resultado.ancho());
        assertEquals(90, resultado.alto());
        assertEsWebp(resultado.bytes());
    }

    @Test
    void conservaLaTransparenciaDelPng() throws IOException {

        BufferedImage original = new BufferedImage(1000, 500, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = original.createGraphics();
        // Mitad izquierda transparente, mitad derecha roja opaca.
        g.setColor(new Color(220, 30, 40, 255));
        g.fillRect(500, 0, 500, 500);
        g.dispose();

        byte[] png = aPng(original);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(png);
        BufferedImage releida = ImageIO.read(new ByteArrayInputStream(resultado.bytes()));

        assertNotNull(releida);
        assertEquals(800, releida.getWidth());
        assertTrue(releida.getColorModel().hasAlpha(),
                "El WebP de salida debe conservar el canal alfa");

        // El píxel de la zona transparente sigue transparente.
        int transparente = releida.getRGB(60, 60);
        assertEquals(0, (transparente >>> 24), "El píxel debe seguir siendo transparente");

        // El píxel de la zona roja es opaco.
        int opaco = releida.getRGB(700, 60);
        assertEquals(255, (opaco >>> 24), "El píxel rojo debe ser opaco");
    }

    @Test
    void corrigeLaOrientacionExif() throws IOException {

        // 1200x600 con una esquina roja arriba a la izquierda.
        BufferedImage original = new BufferedImage(1200, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = original.createGraphics();
        g.setColor(new Color(20, 20, 200));
        g.fillRect(0, 0, 1200, 600);
        g.setColor(new Color(230, 20, 20));
        g.fillRect(0, 0, 300, 150);
        g.dispose();

        byte[] jpeg = conOrientacionExif(aJpeg(original, 0.95f), 6);

        ProcesadorImagen.ImagenOptimizada resultado = procesador.procesar(jpeg);

        // Orientación 6 = girar 90 grados a la derecha: 1200x600 -> 600x1200
        assertEquals(400, resultado.ancho());
        assertEquals(800, resultado.alto());

        BufferedImage releida = ImageIO.read(new ByteArrayInputStream(resultado.bytes()));

        int esquinaSuperiorDerecha = releida.getRGB(370, 40);
        int esquinaSuperiorIzquierda = releida.getRGB(30, 40);

        assertTrue(rojo(esquinaSuperiorDerecha),
                "La esquina roja debe quedar arriba a la derecha tras girar: "
                        + Integer.toHexString(esquinaSuperiorDerecha));
        assertTrue(azul(esquinaSuperiorIzquierda),
                "La esquina opuesta debe ser azul: "
                        + Integer.toHexString(esquinaSuperiorIzquierda));
    }

    // ------------------------------------------------------------------
    // Rechazos
    // ------------------------------------------------------------------

    @Test
    void rechazaArchivoQueNoEsUnaImagen() {
        byte[] texto = "Esto no es una imagen, es un archivo de texto".getBytes();

        ImagenInvalidaException error = assertThrows(ImagenInvalidaException.class,
                () -> procesador.procesar(texto));

        assertTrue(error.getMessage().toLowerCase().contains("imagen"));
    }

    @Test
    void rechazaGifAunqueSeRenombreAJpg() throws IOException {
        BufferedImage imagen = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, "gif", salida);

        // El nombre del archivo no importa: el contenido GIF no es aceptado.
        assertThrows(ImagenInvalidaException.class,
                () -> procesador.procesar(salida.toByteArray()));
    }

    @Test
    void rechazaArchivosVacios() {
        assertThrows(ImagenInvalidaException.class, () -> procesador.procesar(new byte[0]));
        assertThrows(ImagenInvalidaException.class, () -> procesador.procesar(null));
    }

    @Test
    void rechazaArchivoQueSuperaElLimiteDe15Mb() {
        byte[] enorme = new byte[(int) MAX_BYTES + 1];
        // Firma JPEG válida al inicio: se rechaza por tamaño antes de decodificar.
        enorme[0] = (byte) 0xFF;
        enorme[1] = (byte) 0xD8;
        enorme[2] = (byte) 0xFF;

        ImagenInvalidaException error = assertThrows(ImagenInvalidaException.class,
                () -> procesador.procesar(enorme));

        assertTrue(error.getMessage().contains("15 MB"));
    }

    @Test
    void rechazaImagenesConDemasiadosPixeles() throws IOException {
        ProcesadorImagen limitado =
                new ProcesadorImagen(MAX_BYTES, 800, 800, 0.78, 100_000, 1);
        limitado.comprobarCodificadorWebp();

        byte[] jpeg = aJpeg(fotoDegradada(500, 400), 0.9f); // 200.000 px

        ImagenInvalidaException error = assertThrows(ImagenInvalidaException.class,
                () -> limitado.procesar(jpeg));

        assertTrue(error.getMessage().toLowerCase().contains("píxeles"));
    }

    @Test
    void rechazaJpegTruncado() throws IOException {
        byte[] jpeg = aJpeg(fotoDegradada(800, 600), 0.9f);
        byte[] truncado = Arrays.copyOf(jpeg, jpeg.length / 3);

        assertThrows(ImagenInvalidaException.class, () -> procesador.procesar(truncado));
    }

    @Test
    void rechazaPngConCabeceraValidaPeroContenidoRoto() {
        byte[] roto = new byte[64];
        byte[] firma = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        System.arraycopy(firma, 0, roto, 0, firma.length);

        assertThrows(ImagenInvalidaException.class, () -> procesador.procesar(roto));
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private void assertEsWebp(byte[] datos) {
        assertTrue(datos.length > 16, "El WebP debe tener contenido");
        assertEquals("RIFF", new String(datos, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
        assertEquals("WEBP", new String(datos, 8, 4, java.nio.charset.StandardCharsets.US_ASCII));

        // Además de la firma, ImageIO debe poder leerlo como WebP.
        Iterator<javax.imageio.ImageReader> lectores =
                ImageIO.getImageReadersByFormatName("webp");
        assertTrue(lectores.hasNext(), "Debe existir un lector WebP");
    }

    private boolean rojo(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return r > 150 && g < 110 && b < 110;
    }

    private boolean azul(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return b > 150 && r < 110 && g < 110;
    }

    private BufferedImage fotoDegradada(int ancho, int alto) {
        BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        pintarDegradado(imagen);

        Graphics2D g = imagen.createGraphics();
        g.setColor(Color.WHITE);
        g.fillOval(ancho / 8, alto / 8, ancho / 3, alto / 3);
        g.setColor(Color.BLACK);
        g.fillRect(ancho / 2, alto / 2, ancho / 4, alto / 4);
        g.dispose();

        return imagen;
    }

    private void pintarDegradado(BufferedImage imagen) {
        Graphics2D g = imagen.createGraphics();
        for (int x = 0; x < imagen.getWidth(); x += 4) {
            int tono = (int) (255.0 * x / Math.max(1, imagen.getWidth()));
            g.setColor(new Color(tono, 120, 255 - tono));
            g.fillRect(x, 0, 4, imagen.getHeight());
        }
        g.dispose();
    }

    private byte[] aJpeg(BufferedImage imagen, float calidad) throws IOException {
        Iterator<ImageWriter> escritores = ImageIO.getImageWritersByFormatName("jpeg");
        ImageWriter escritor = escritores.next();
        ImageWriteParam parametros = escritor.getDefaultWriteParam();
        parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parametros.setCompressionQuality(calidad);

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ImageOutputStream flujo = ImageIO.createImageOutputStream(salida)) {
            escritor.setOutput(flujo);
            escritor.write(null, new IIOImage(imagen, null, null), parametros);
        } finally {
            escritor.dispose();
        }
        return salida.toByteArray();
    }

    private byte[] aPng(BufferedImage imagen) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(imagen, "png", salida));
        return salida.toByteArray();
    }

    private byte[] aWebp(BufferedImage imagen, float calidad) throws IOException {
        ImageWriter escritor = ImageIO.getImageWritersByMIMEType("image/webp").next();
        ImageWriteParam parametros = escritor.getDefaultWriteParam();
        parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parametros.setCompressionType("Lossy");
        parametros.setCompressionQuality(calidad);

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ImageOutputStream flujo = ImageIO.createImageOutputStream(salida)) {
            escritor.setOutput(flujo);
            escritor.write(null, new IIOImage(imagen, null, null), parametros);
        } finally {
            escritor.dispose();
        }
        return salida.toByteArray();
    }

    /**
     * Inserta un bloque EXIF mínimo con la orientación indicada justo
     * después del marcador SOI del JPEG.
     */
    private byte[] conOrientacionExif(byte[] jpeg, int orientacion) {

        byte[] app1 = new byte[]{
                (byte) 0xFF, (byte) 0xE1,       // marcador APP1
                0x00, 0x22,                     // longitud (34 bytes)
                0x45, 0x78, 0x69, 0x66, 0x00, 0x00, // "Exif\0\0"
                0x49, 0x49, 0x2A, 0x00,         // TIFF little endian
                0x08, 0x00, 0x00, 0x00,         // offset del IFD0
                0x01, 0x00,                     // 1 entrada
                0x12, 0x01,                     // etiqueta Orientation (0x0112)
                0x03, 0x00,                     // tipo SHORT
                0x01, 0x00, 0x00, 0x00,         // 1 valor
                (byte) orientacion, 0x00, 0x00, 0x00, // valor
                0x00, 0x00, 0x00, 0x00          // siguiente IFD
        };

        byte[] resultado = new byte[jpeg.length + app1.length];
        resultado[0] = jpeg[0];
        resultado[1] = jpeg[1];
        System.arraycopy(app1, 0, resultado, 2, app1.length);
        System.arraycopy(jpeg, 2, resultado, 2 + app1.length, jpeg.length - 2);

        return resultado;
    }

    /** Comprobación auxiliar de que el WebP no es en realidad un JPEG. */
    @Test
    void elArchivoGeneradoNoEsUnJpegRenombrado() throws IOException {
        byte[] jpeg = aJpeg(fotoDegradada(1000, 800), 0.9f);
        byte[] webp = procesador.procesar(jpeg).bytes();

        assertFalse(webp.length > 2
                        && (webp[0] & 0xFF) == 0xFF
                        && (webp[1] & 0xFF) == 0xD8,
                "No debe devolverse un JPEG con extensión .webp");
        assertArrayEquals("RIFF".getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                Arrays.copyOfRange(webp, 0, 4));
    }
}
