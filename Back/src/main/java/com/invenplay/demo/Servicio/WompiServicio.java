package com.invenplay.demo.Servicio;

import com.invenplay.demo.config.WompiConfiguracion;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Todo lo que se habla con Wompi: firma de integridad del checkout, arma la
 * URL del Web Checkout, valida la firma de los eventos y consulta una
 * transacción por API.
 *
 * <p>Los secretos nunca salen del servidor: el navegador solo recibe la URL
 * ya firmada y la llave pública.</p>
 */
@Service
public class WompiServicio {

    private static final Logger registro = LoggerFactory.getLogger(WompiServicio.class);

    private static final DateTimeFormatter FORMATO_EXPIRACION =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private final WompiConfiguracion configuracion;
    private final JsonMapper mapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    public WompiServicio(WompiConfiguracion configuracion, JsonMapper mapper) {
        this.configuracion = configuracion;
        this.mapper = mapper;
    }

    /* ---------------------------------------------------------
       Firma de integridad del checkout
       --------------------------------------------------------- */

    /**
     * SHA-256 de {@code referencia + montoEnCentavos + moneda + [expiracion] +
     * secreto}. Es el valor que va en {@code signature:integrity}.
     */
    public String firmaIntegridad(String referencia, long montoCentavos,
                                  String moneda, String expiracion) {

        StringBuilder cadena = new StringBuilder()
                .append(referencia)
                .append(montoCentavos)
                .append(moneda);

        if (expiracion != null && !expiracion.isBlank()) {
            cadena.append(expiracion);
        }

        cadena.append(configuracion.getSecretoIntegridad());

        return sha256Hex(cadena.toString());
    }

    /**
     * Arma la URL del Web Checkout con la firma ya calculada. Los valores se
     * codifican uno a uno para no tocar el nombre del parámetro
     * {@code signature:integrity} (los dos puntos son válidos en una query).
     */
    public String urlCheckout(String referencia, long montoCentavos,
                              String expiracion, String correo,
                              long ivaCentavos) {

        String firma = firmaIntegridad(referencia, montoCentavos, "COP", expiracion);

        StringBuilder url = new StringBuilder(configuracion.getUrlCheckout());

        boolean primero = !url.toString().contains("?");

        primero = agregar(url, "public-key", configuracion.getLlavePublica(), primero);
        primero = agregar(url, "currency", "COP", primero);
        primero = agregar(url, "amount-in-cents", String.valueOf(montoCentavos), primero);
        primero = agregar(url, "reference", referencia, primero);
        primero = agregar(url, "signature:integrity", firma, primero);
        primero = agregar(url, "redirect-url", configuracion.getUrlRetorno(), primero);

        if (correo != null && !correo.isBlank()) {
            primero = agregar(url, "customer-data:email", correo, primero);
        }

        if (ivaCentavos > 0) {
            primero = agregar(url, "tax-in-cents:vat", String.valueOf(ivaCentavos), primero);
        }

        agregar(url, "expiration-time", expiracion, primero);

        return url.toString();
    }

    /** Fecha de expiración del checkout, en el formato que exige Wompi. */
    public String expiracion() {
        return OffsetDateTime.now(ZoneOffset.UTC)
                .plusMinutes(configuracion.getVigenciaMinutos())
                .withNano(0)
                .format(FORMATO_EXPIRACION);
    }

    private static boolean agregar(StringBuilder url, String nombre,
                                   String valor, boolean primero) {
        url.append(primero ? '?' : '&')
                .append(nombre)
                .append('=')
                .append(URLEncoder.encode(valor, StandardCharsets.UTF_8));
        return false;
    }

    /* ---------------------------------------------------------
       Eventos (webhook)
       --------------------------------------------------------- */

    /**
     * Valida el {@code checksum} de un evento de Wompi.
     *
     * <p>El valor se calcula concatenando, en el orden que trae
     * {@code signature.properties}, los valores de esos campos dentro de
     * {@code data}, más {@code timestamp} y el secreto de eventos.</p>
     */
    public boolean eventoValido(JsonNode evento, String checksumEncabezado) {

        if (evento == null || !configuracion.puedeValidarEventos()) {
            return false;
        }

        JsonNode firma = evento.path("signature");
        String checksum = firma.path("checksum").asText("");

        if (checksum.isBlank()) {
            checksum = checksumEncabezado == null ? "" : checksumEncabezado.trim();
        }

        if (checksum.isBlank()) {
            return false;
        }

        JsonNode propiedades = firma.path("properties");
        if (!propiedades.isArray() || propiedades.isEmpty()) {
            return false;
        }

        JsonNode datos = evento.path("data");
        StringBuilder cadena = new StringBuilder();

        for (JsonNode propiedad : propiedades) {
            cadena.append(valorEnRuta(datos, propiedad.asText("")));
        }

        cadena.append(evento.path("timestamp").asText(""));
        cadena.append(configuracion.getSecretoEventos());

        String esperado = sha256Hex(cadena.toString());

        return MessageDigest.isEqual(
                esperado.getBytes(StandardCharsets.UTF_8),
                checksum.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    /** Sigue una ruta con puntos ("transaction.status") dentro del evento. */
    private static String valorEnRuta(JsonNode nodo, String ruta) {
        if (ruta == null || ruta.isBlank()) {
            return "";
        }

        JsonNode actual = nodo;

        for (String parte : ruta.split("\\.")) {
            actual = actual.path(parte);
        }

        return actual.asText("");
    }

    /* ---------------------------------------------------------
       Consulta de una transacción (reconciliación)
       --------------------------------------------------------- */

    /**
     * Consulta una transacción directamente en la API de Wompi. Se usa
     * cuando el evento no llegó o el usuario vuelve antes de que se procese.
     *
     * @return el nodo {@code data} de la transacción.
     */
    public JsonNode consultarTransaccion(String idTransaccion) {

        if (!configuracion.puedeConsultarTransacciones()) {
            throw new IllegalStateException(
                    "La consulta de transacciones no está configurada");
        }

        if (idTransaccion == null || idTransaccion.isBlank()) {
            throw new IllegalArgumentException("Falta el id de la transacción");
        }

        String url = configuracion.getUrlApi() + "/transactions/"
                + URLEncoder.encode(idTransaccion.trim(), StandardCharsets.UTF_8);

        HttpRequest solicitud = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("Authorization", "Bearer " + configuracion.getLlavePrivada())
                .header("Accept", "application/json")
                .GET()
                .build();

        try {
            HttpResponse<String> respuesta = http.send(
                    solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (respuesta.statusCode() != 200) {
                registro.warn("Wompi respondió {} al consultar la transacción {}",
                        respuesta.statusCode(), idTransaccion);
                throw new IllegalStateException(
                        "Wompi no devolvió la transacción consultada");
            }

            JsonNode cuerpo = mapper.readTree(respuesta.body());
            JsonNode datos = cuerpo.path("data");

            if (datos.isMissingNode() || datos.isNull()) {
                throw new IllegalStateException(
                        "Wompi no devolvió la transacción consultada");
            }

            return datos;

        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo consultar la transacción en Wompi", error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Se interrumpió la consulta a Wompi", error);
        }
    }

    /* ---------------------------------------------------------
       Utilidades
       --------------------------------------------------------- */

    /** SHA-256 en hexadecimal minúscula. */
    public static String sha256Hex(String valor) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256")
                    .digest(valor.getBytes(StandardCharsets.UTF_8));

            char[] salida = new char[resumen.length * 2];

            for (int i = 0; i < resumen.length; i++) {
                int b = resumen[i] & 0xFF;
                salida[i * 2] = HEX[b >>> 4];
                salida[i * 2 + 1] = HEX[b & 0x0F];
            }

            return new String(salida);

        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("Java no tiene SHA-256 disponibles", error);
        }
    }
}
