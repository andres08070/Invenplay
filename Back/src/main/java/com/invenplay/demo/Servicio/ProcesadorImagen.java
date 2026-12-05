package com.invenplay.demo.Servicio;

import jakarta.annotation.PostConstruct;
import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.util.exif.ExifUtils;
import net.coobird.thumbnailator.util.exif.Orientation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Convierte una fotografía subida por el usuario en una imagen WebP
 * optimizada.
 *
 * <p>Pasos, en este orden:</p>
 * <ol>
 *   <li>Comprueba el tamaño del archivo y su contenido real (firma de
 *       bytes), sin fiarse de la extensión ni del Content-Type.</li>
 *   <li>Lee solo la cabecera para conocer las dimensiones y rechaza
 *       imágenes con demasiados píxeles antes de reservar memoria.</li>
 *   <li>Decodifica con submuestreo: nunca se descomprime a resolución
 *       completa una foto enorme.</li>
 *   <li>Corrige la orientación EXIF.</li>
 *   <li>Redimensiona proporcionalmente sin ampliar imágenes pequeñas.</li>
 *   <li>Codifica en WebP con calidad 0.78 conservando la transparencia.</li>
 * </ol>
 *
 * <p>El número de fotografías procesadas en paralelo está limitado por un
 * semáforo para que varias subidas simultáneas no agoten la memoria del
 * servidor.</p>
 */
@Component
public class ProcesadorImagen {

    public static final String MIME_WEBP = "image/webp";

    /** Firmas de archivo aceptadas. */
    private static final byte[] FIRMA_PNG = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] FIRMA_RIFF = {0x52, 0x49, 0x46, 0x46}; // "RIFF"
    private static final byte[] FIRMA_WEBP = {0x57, 0x45, 0x42, 0x50}; // "WEBP"

    private static final Logger log = LoggerFactory.getLogger(ProcesadorImagen.class);

    private final long maxBytes;
    private final int anchoMax;
    private final int altoMax;
    private final float calidad;
    private final long maxPixeles;
    private final Semaphore turnos;

    private volatile boolean webpDisponible;

    public ProcesadorImagen(
            @Value("${app.imagenes.max-bytes:15728640}") long maxBytes,
            @Value("${app.imagenes.ancho-max:800}") int anchoMax,
            @Value("${app.imagenes.alto-max:800}") int altoMax,
            @Value("${app.imagenes.calidad:0.78}") double calidad,
            @Value("${app.imagenes.max-pixeles:40000000}") long maxPixeles,
            @Value("${app.imagenes.concurrencia:2}") int concurrencia) {

        if (anchoMax < 1 || altoMax < 1) {
            throw new IllegalStateException(
                    "La configuración de tamaño de las fotografías no es válida");
        }
        if (calidad <= 0 || calidad > 1) {
            throw new IllegalStateException(
                    "La calidad WebP debe estar entre 0 y 1");
        }
        if (maxBytes < 1 || maxPixeles < 1) {
            throw new IllegalStateException(
                    "Los límites de las fotografías no son válidos");
        }

        this.maxBytes = maxBytes;
        this.anchoMax = anchoMax;
        this.altoMax = altoMax;
        this.calidad = (float) calidad;
        this.maxPixeles = maxPixeles;
        this.turnos = new Semaphore(Math.max(1, concurrencia), true);
    }

    /**
     * Comprueba al arrancar que el escritor WebP esté realmente disponible
     * (la librería nativa se carga en este momento). Si falta, la
     * aplicación sigue arrancando pero rechaza las subidas con un mensaje
     * claro en lugar de guardar un JPEG con extensión .webp.
     */
    @PostConstruct
    void comprobarCodificadorWebp() {
        try {
            Iterator<ImageWriter> escritores = ImageIO.getImageWritersByMIMEType(MIME_WEBP);

            if (!escritores.hasNext()) {
                webpDisponible = false;
                log.error("No hay ningún escritor WebP registrado en ImageIO. "
                        + "Las fotografías de producto no se podrán guardar.");
                return;
            }

            String escritor = escritores.next().getClass().getName();
            byte[] prueba = codificarWebp(imagenDePrueba());

            if (!esWebp(prueba)) {
                webpDisponible = false;
                log.error("El escritor WebP {} no generó un archivo WebP válido. "
                        + "Las fotografías de producto no se podrán guardar.", escritor);
                return;
            }

            webpDisponible = true;
            log.info("Codificador WebP disponible: {} ({} bytes de prueba). "
                            + "Fotografías: máximo {}x{} px, calidad {}, límite {} MB.",
                    escritor, prueba.length, anchoMax, altoMax, calidad,
                    maxBytes / (1024 * 1024));

        } catch (RuntimeException | LinkageError e) {
            webpDisponible = false;
            log.error("No se pudo cargar el codificador WebP ({}). "
                            + "Las fotografías de producto no se podrán guardar.",
                    e.getMessage());
        }
    }

    public boolean isWebpDisponible() {
        return webpDisponible;
    }

    public long getMaxBytes() {
        return maxBytes;
    }

    public int getAnchoMax() {
        return anchoMax;
    }

    public int getAltoMax() {
        return altoMax;
    }

    /**
     * Procesa la fotografía original y devuelve únicamente la versión
     * optimizada. Nunca se conserva el archivo recibido.
     *
     * @param original contenido real del archivo subido
     * @throws ImagenInvalidaException      si el archivo no es una imagen
     *                                      válida o supera los límites
     * @throws ImagenOcupadaException       si el servidor está procesando
     *                                      demasiadas imágenes a la vez
     * @throws AlmacenamientoImagenException si el codificador WebP no está
     *                                      disponible o falla
     */
    public ImagenOptimizada procesar(byte[] original) {

        if (!webpDisponible) {
            throw new AlmacenamientoImagenException(
                    "El servidor no tiene disponible el codificador WebP");
        }
        if (original == null || original.length == 0) {
            throw new ImagenInvalidaException("El archivo está vacío");
        }
        if (original.length > maxBytes) {
            throw new ImagenInvalidaException(
                    "La fotografía supera el límite de " + (maxBytes / (1024 * 1024)) + " MB");
        }

        Formato formato = detectarFormato(original);

        if (formato == null) {
            throw new ImagenInvalidaException(
                    "El archivo no es una imagen válida. Usa JPEG, PNG o WebP");
        }
        if (!estaCompleta(original, formato)) {
            throw new ImagenInvalidaException(
                    "La imagen está incompleta o dañada. Vuelve a seleccionar el archivo");
        }

        boolean turno = false;

        try {
            turno = turnos.tryAcquire(10, TimeUnit.SECONDS);

            if (!turno) {
                throw new ImagenOcupadaException(
                        "El servidor está procesando otras fotografías. "
                                + "Inténtalo de nuevo en unos segundos");
            }

            return procesarConTurno(original, formato);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ImagenOcupadaException(
                    "El procesamiento de la fotografía fue interrumpido. Inténtalo de nuevo");
        } finally {
            if (turno) {
                turnos.release();
            }
        }
    }

    private ImagenOptimizada procesarConTurno(byte[] original, Formato formato) {

        BufferedImage decodificada;
        Orientation orientacion;

        try (ImageInputStream entrada =
                     ImageIO.createImageInputStream(new ByteArrayInputStream(original))) {

            if (entrada == null) {
                throw new ImagenInvalidaException(
                        "No se pudo leer la imagen. Verifica que el archivo no esté dañado");
            }

            Iterator<ImageReader> lectores =
                    ImageIO.getImageReadersByFormatName(formato.formatoImageIO);

            if (!lectores.hasNext()) {
                throw new ImagenInvalidaException(
                        "El formato de la imagen no es compatible");
            }

            ImageReader lector = lectores.next();

            try {
                lector.setInput(entrada, true, true);

                int ancho = lector.getWidth(0);
                int alto = lector.getHeight(0);

                if (ancho <= 0 || alto <= 0) {
                    throw new ImagenInvalidaException(
                            "La imagen no tiene dimensiones válidas");
                }
                if ((long) ancho * alto > maxPixeles) {
                    throw new ImagenInvalidaException(
                            "La imagen tiene demasiados píxeles (máximo "
                                    + (maxPixeles / 1_000_000) + " megapíxeles)");
                }

                ImageReadParam parametros = lector.getDefaultReadParam();
                int submuestreo = calcularSubmuestreo(ancho, alto);

                if (submuestreo > 1) {
                    parametros.setSourceSubsampling(submuestreo, submuestreo, 0, 0);
                }

                // No se fuerza el tipo de destino: algunos lectores (JPEG)
                // exigen exactamente su tipo nativo. La transparencia se
                // conserva igual porque se detecta antes de escalar.
                decodificada = lector.read(0, parametros);

                if (decodificada == null) {
                    throw new ImagenInvalidaException(
                            "No se pudo leer la imagen. Verifica que el archivo no esté dañado");
                }

                orientacion = leerOrientacion(formato, original);

            } finally {
                lector.dispose();
            }

        } catch (ImagenInvalidaException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            log.debug("Imagen rechazada al decodificar", e);
            throw new ImagenInvalidaException(
                    "No se pudo procesar la imagen. Verifica que el archivo no esté dañado");
        }

        BufferedImage orientada = aplicarOrientacion(decodificada, orientacion);
        BufferedImage optimizada = redimensionar(orientada);
        byte[] webp = codificarWebp(optimizada);

        return new ImagenOptimizada(
                webp,
                optimizada.getWidth(),
                optimizada.getHeight(),
                formato,
                original.length,
                webp.length);
    }

    // ------------------------------------------------------------------
    // Validación del contenido real del archivo
    // ------------------------------------------------------------------

    private Formato detectarFormato(byte[] datos) {

        if (datos.length >= 3
                && (datos[0] & 0xFF) == 0xFF
                && (datos[1] & 0xFF) == 0xD8
                && (datos[2] & 0xFF) == 0xFF) {
            return Formato.JPEG;
        }

        if (datos.length >= FIRMA_PNG.length && coincide(datos, 0, FIRMA_PNG)) {
            return Formato.PNG;
        }

        if (datos.length >= 12
                && coincide(datos, 0, FIRMA_RIFF)
                && coincide(datos, 8, FIRMA_WEBP)) {
            return Formato.WEBP;
        }

        return null;
    }

    private boolean coincide(byte[] datos, int desde, byte[] firma) {
        for (int i = 0; i < firma.length; i++) {
            if (datos[desde + i] != firma[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean esWebp(byte[] datos) {
        return datos != null
                && datos.length >= 12
                && coincide(datos, 0, FIRMA_RIFF)
                && coincide(datos, 8, FIRMA_WEBP);
    }

    /**
     * Comprueba que el archivo no esté truncado mirando su estructura final:
     * un JPEG termina en EOI (FF D9), un PNG en IEND y un WebP declara en la
     * cabecera RIFF el tamaño que realmente ocupa.
     */
    private boolean estaCompleta(byte[] datos, Formato formato) {

        return switch (formato) {
            case JPEG -> {
                int desde = Math.max(0, datos.length - 128);
                boolean encontrado = false;

                for (int i = datos.length - 2; i >= desde; i--) {
                    if ((datos[i] & 0xFF) == 0xFF && (datos[i + 1] & 0xFF) == 0xD9) {
                        encontrado = true;
                        break;
                    }
                }
                yield encontrado;
            }
            case PNG -> {
                byte[] iend = {0x49, 0x45, 0x4E, 0x44}; // "IEND"
                int desde = Math.max(0, datos.length - 32);
                boolean encontrado = false;

                for (int i = datos.length - iend.length; i >= desde; i--) {
                    if (coincide(datos, i, iend)) {
                        encontrado = true;
                        break;
                    }
                }
                yield encontrado;
            }
            case WEBP -> {
                long declarado = (datos[4] & 0xFFL)
                        | ((datos[5] & 0xFFL) << 8)
                        | ((datos[6] & 0xFFL) << 16)
                        | ((datos[7] & 0xFFL) << 24);
                yield datos.length >= declarado + 8;
            }
        };
    }

    /**
     * Factor de submuestreo (potencia de 2) para decodificar como máximo el
     * doble del tamaño final. En una foto de 6000x4000 se decodifica a
     * 1500x1000 en lugar de a resolución completa: menos memoria y menos
     * tiempo, con calidad suficiente para el resultado de 800 px.
     */
    private int calcularSubmuestreo(int ancho, int alto) {

        int objetivo = Math.max(anchoMax, altoMax) * 2;
        int mayor = Math.max(ancho, alto);
        int factor = 1;

        while (factor < 16 && mayor / (factor * 2) >= objetivo) {
            factor *= 2;
        }

        return factor;
    }

    // ------------------------------------------------------------------
    // Orientación EXIF
    // ------------------------------------------------------------------

    private Orientation leerOrientacion(Formato formato, byte[] datos) {

        if (formato != Formato.JPEG) {
            return Orientation.TOP_LEFT;
        }

        try {
            byte[] exif = extraerExif(datos);

            if (exif == null) {
                return Orientation.TOP_LEFT;
            }

            Orientation orientacion = ExifUtils.getOrientationFromExif(exif);
            return orientacion != null ? orientacion : Orientation.TOP_LEFT;

        } catch (RuntimeException e) {
            // Sin EXIF, o EXIF dañado: se deja la imagen como está.
            log.debug("La imagen no tiene orientación EXIF legible", e);
            return Orientation.TOP_LEFT;
        }
    }

    /**
     * Extrae el bloque EXIF del JPEG (segmento APP1) tal como lo espera
     * Thumbnailator: empezando en "Exif".
     */
    private byte[] extraerExif(byte[] datos) {

        if (datos.length < 4
                || (datos[0] & 0xFF) != 0xFF
                || (datos[1] & 0xFF) != 0xD8) {
            return null;
        }

        int posicion = 2;

        while (posicion + 4 <= datos.length) {

            if ((datos[posicion] & 0xFF) != 0xFF) {
                return null;
            }

            int marcador = datos[posicion + 1] & 0xFF;

            // Marcadores sin longitud: relleno y reinicio.
            if (marcador == 0x01 || (marcador >= 0xD0 && marcador <= 0xD8)) {
                posicion += 2;
                continue;
            }

            // Inicio de los datos comprimidos: ya no hay más metadatos.
            if (marcador == 0xDA || marcador == 0xD9) {
                return null;
            }

            int largo = ((datos[posicion + 2] & 0xFF) << 8)
                    | (datos[posicion + 3] & 0xFF);

            if (largo < 2 || posicion + 2 + largo > datos.length) {
                return null;
            }

            if (marcador == 0xE1
                    && largo >= 8
                    && datos[posicion + 4] == 'E'
                    && datos[posicion + 5] == 'x'
                    && datos[posicion + 6] == 'i'
                    && datos[posicion + 7] == 'f') {

                return Arrays.copyOfRange(datos, posicion + 4, posicion + 2 + largo);
            }

            posicion += 2 + largo;
        }

        return null;
    }

    /**
     * Aplica la orientación EXIF girando o reflejando la imagen. Los casos
     * 5, 6, 7 y 8 intercambian ancho y alto.
     */
    private BufferedImage aplicarOrientacion(BufferedImage imagen, Orientation orientacion) {

        if (orientacion == null || orientacion == Orientation.TOP_LEFT) {
            return imagen;
        }

        int ancho = imagen.getWidth();
        int alto = imagen.getHeight();
        boolean intercambia = false;
        AffineTransform transformacion = new AffineTransform();

        switch (orientacion) {
            case TOP_RIGHT -> {
                // Reflejo horizontal
                transformacion.setTransform(-1, 0, 0, 1, ancho - 1, 0);
            }
            case BOTTOM_RIGHT -> {
                // Giro de 180 grados
                transformacion.setTransform(-1, 0, 0, -1, ancho - 1, alto - 1);
            }
            case BOTTOM_LEFT -> {
                // Reflejo vertical
                transformacion.setTransform(1, 0, 0, -1, 0, alto - 1);
            }
            case LEFT_TOP -> {
                // Traspuesta (diagonal principal)
                transformacion.setTransform(0, 1, 1, 0, 0, 0);
                intercambia = true;
            }
            case RIGHT_TOP -> {
                // Giro de 90 grados en sentido horario
                transformacion.setTransform(0, 1, -1, 0, alto - 1, 0);
                intercambia = true;
            }
            case RIGHT_BOTTOM -> {
                // Traspuesta (diagonal secundaria)
                transformacion.setTransform(0, -1, -1, 0, alto - 1, ancho - 1);
                intercambia = true;
            }
            case LEFT_BOTTOM -> {
                // Giro de 90 grados en sentido antihorario
                transformacion.setTransform(0, -1, 1, 0, 0, ancho - 1);
                intercambia = true;
            }
            default -> {
                return imagen;
            }
        }

        int anchoDestino = intercambia ? alto : ancho;
        int altoDestino = intercambia ? ancho : alto;

        int tipo = imagen.getColorModel().hasAlpha()
                ? BufferedImage.TYPE_INT_ARGB
                : BufferedImage.TYPE_INT_RGB;

        BufferedImage destino = new BufferedImage(anchoDestino, altoDestino, tipo);
        Graphics2D grafico = destino.createGraphics();

        try {
            grafico.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            grafico.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            grafico.drawImage(imagen, transformacion, null);
        } finally {
            grafico.dispose();
        }

        return destino;
    }

    // ------------------------------------------------------------------
    // Redimensionado proporcional
    // ------------------------------------------------------------------

    private BufferedImage redimensionar(BufferedImage imagen) {

        int ancho = imagen.getWidth();
        int alto = imagen.getHeight();

        // No se amplían las fotografías que ya son más pequeñas.
        double escala = Math.min(1.0, Math.min(
                anchoMax / (double) ancho,
                altoMax / (double) alto));

        if (escala >= 1.0) {
            return imagen;
        }

        int anchoDestino = Math.max(1, (int) Math.round(ancho * escala));
        int altoDestino = Math.max(1, (int) Math.round(alto * escala));
        int tipo = imagen.getColorModel().hasAlpha()
                ? BufferedImage.TYPE_INT_ARGB
                : BufferedImage.TYPE_INT_RGB;

        try {
            return Thumbnails.of(imagen)
                    .size(anchoDestino, altoDestino)
                    .keepAspectRatio(true)
                    .imageType(tipo)
                    .asBufferedImage();
        } catch (IOException | RuntimeException e) {
            throw new AlmacenamientoImagenException(
                    "No se pudo redimensionar la fotografía", e);
        }
    }

    // ------------------------------------------------------------------
    // Codificación WebP
    // ------------------------------------------------------------------

    private byte[] codificarWebp(BufferedImage imagen) {

        Iterator<ImageWriter> escritores = ImageIO.getImageWritersByMIMEType(MIME_WEBP);

        if (!escritores.hasNext()) {
            throw new AlmacenamientoImagenException(
                    "El servidor no tiene disponible el codificador WebP");
        }

        ImageWriter escritor = escritores.next();

        try {
            ImageWriteParam parametros = escritor.getDefaultWriteParam();

            if (parametros.canWriteCompressed()) {
                parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);

                String[] tipos = parametros.getCompressionTypes();

                if (tipos != null) {
                    for (String tipo : tipos) {
                        if ("Lossy".equalsIgnoreCase(tipo)) {
                            parametros.setCompressionType(tipo);
                            break;
                        }
                    }
                }
                parametros.setCompressionQuality(calidad);
            }

            ByteArrayOutputStream salida = new ByteArrayOutputStream(64 * 1024);

            try (ImageOutputStream flujo = ImageIO.createImageOutputStream(salida)) {

                if (flujo == null) {
                    throw new AlmacenamientoImagenException(
                            "No se pudo preparar la salida de la imagen");
                }

                escritor.setOutput(flujo);
                escritor.write(null, new IIOImage(imagen, null, null), parametros);
            }

            byte[] webp = salida.toByteArray();

            if (!esWebp(webp)) {
                throw new AlmacenamientoImagenException(
                        "El codificador no generó un archivo WebP válido");
            }

            return webp;

        } catch (IOException | RuntimeException e) {
            if (e instanceof AlmacenamientoImagenException almacenamiento) {
                throw almacenamiento;
            }
            throw new AlmacenamientoImagenException(
                    "No se pudo codificar la fotografía en WebP", e);
        } finally {
            escritor.dispose();
        }
    }

    private BufferedImage imagenDePrueba() {
        BufferedImage imagen = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        Graphics2D grafico = imagen.createGraphics();
        try {
            grafico.setColor(new java.awt.Color(200, 40, 60, 180));
            grafico.fillRect(0, 0, 8, 8);
        } finally {
            grafico.dispose();
        }
        return imagen;
    }

    /** Formato real del archivo, detectado por su firma de bytes. */
    public enum Formato {
        JPEG("jpeg", "JPEG"),
        PNG("png", "PNG"),
        WEBP("webp", "WebP");

        private final String formatoImageIO;
        private final String etiqueta;

        Formato(String formatoImageIO, String etiqueta) {
            this.formatoImageIO = formatoImageIO;
            this.etiqueta = etiqueta;
        }

        public String getEtiqueta() {
            return etiqueta;
        }
    }

    /**
     * Resultado del procesamiento: solo los bytes WebP que se guardan y los
     * datos necesarios para informar del ahorro conseguido.
     */
    public record ImagenOptimizada(
            byte[] bytes,
            int ancho,
            int alto,
            Formato formatoEntrada,
            long bytesOriginales,
            long bytesFinales) {

        public int ahorroPorcentaje() {
            if (bytesOriginales <= 0) {
                return 0;
            }
            long ahorro = bytesOriginales - bytesFinales;
            return (int) Math.round(ahorro * 100.0 / bytesOriginales);
        }
    }
}
