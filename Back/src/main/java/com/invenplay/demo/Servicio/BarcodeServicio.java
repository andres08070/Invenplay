package com.invenplay.demo.Servicio;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.invenplay.demo.BD.ProductoBarcodeCache;
import com.invenplay.demo.BD.ProductoSugeridoDto;
import com.invenplay.demo.BD.ResultadoBarcodeDto;
import com.invenplay.demo.Repositorio.RepositorioProductoBarcodeCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Busca productos por código de barras en Open Food Facts.
 *
 * Los resultados se guardan en la tabla productos_barcode_cache para no
 * repetir consultas y para responder rápido si la API no está disponible.
 */
@Service
public class BarcodeServicio {

    private static final Logger log = LoggerFactory.getLogger(BarcodeServicio.class);

    private static final String URL_BASE =
            "https://world.openfoodfacts.org/api/v2/product/";

    private static final String CAMPOS =
            "product_name,product_name_es,generic_name,generic_name_es,"
            + "brands,categories,categories_tags,quantity,image_front_url";

    // Un producto encontrado se conserva 30 días; uno no encontrado, 7 días.
    private static final long DIAS_CACHE_ENCONTRADO = 30;
    private static final long DIAS_CACHE_NO_ENCONTRADO = 7;

    @Autowired
    private RepositorioProductoBarcodeCache repositorioCache;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.barcode.user-agent:InvenPlay/1.0 (contacto@invenplay.com)}")
    private String userAgent;

    @Value("${app.barcode.timeout-ms:7000}")
    private long timeoutMs;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public ResultadoBarcodeDto buscar(String codigoBarras) {

        Optional<ProductoBarcodeCache> cache = repositorioCache.findById(codigoBarras);

        if (cache.isPresent() && cacheVigente(cache.get())) {
            return desdeCache(cache.get());
        }

        try {
            String url = URL_BASE
                    + URLEncoder.encode(codigoBarras, StandardCharsets.UTF_8)
                    + ".json?fields=" + URLEncoder.encode(CAMPOS, StandardCharsets.UTF_8);

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString());

            // Open Food Facts responde 404 cuando el código no existe.
            if (response.statusCode() == 404) {
                return guardarNoEncontrado(codigoBarras, "openfoodfacts");
            }

            if (response.statusCode() != 200) {
                return noDisponible("Open Food Facts respondió con estado "
                        + response.statusCode() + ". Completa los datos manualmente.");
            }

            JsonNode root = objectMapper.readTree(response.body());

            if (root.path("status").asInt(0) != 1) {
                return guardarNoEncontrado(codigoBarras, "openfoodfacts");
            }

            JsonNode producto = root.path("product");

            String nombre = primerTexto(
                    producto.path("product_name_es").asText(null),
                    producto.path("product_name").asText(null),
                    producto.path("generic_name_es").asText(null),
                    producto.path("generic_name").asText(null));

            if (esVacio(nombre)) {
                return guardarNoEncontrado(codigoBarras, "openfoodfacts");
            }

            String marca = limpiar(producto.path("brands").asText(null), 120);
            String contenido = limpiar(producto.path("quantity").asText(null), 80);
            String imagen = limpiar(producto.path("image_front_url").asText(null), 500);
            String categoria = mapearCategoria(
                    producto.path("categories").asText("") + " "
                    + producto.path("categories_tags").toString());

            ProductoSugeridoDto sugerencia = new ProductoSugeridoDto(
                    limpiar(nombre, 120), marca, categoria, contenido, imagen);

            guardarEnCache(codigoBarras, true, sugerencia);

            ResultadoBarcodeDto resultado = new ResultadoBarcodeDto();
            resultado.setDisponible(true);
            resultado.setEncontrado(true);
            resultado.setOrigen("openfoodfacts");
            resultado.setSugerencia(sugerencia);
            resultado.setMensaje("Producto encontrado en Open Food Facts. Revisa los datos antes de guardar.");
            return resultado;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return noDisponible("La consulta fue interrumpida. Completa los datos manualmente.");
        } catch (Exception e) {
            log.warn("Error consultando Open Food Facts: {}", e.getMessage());
            return noDisponible("No se pudo consultar Open Food Facts. Completa los datos manualmente.");
        }
    }

    private boolean cacheVigente(ProductoBarcodeCache cache) {
        if (cache.getFechaConsulta() == null) {
            return false;
        }

        long dias = cache.isEncontrado()
                ? DIAS_CACHE_ENCONTRADO
                : DIAS_CACHE_NO_ENCONTRADO;

        return cache.getFechaConsulta()
                .isAfter(OffsetDateTime.now().minusDays(dias));
    }

    private ResultadoBarcodeDto desdeCache(ProductoBarcodeCache cache) {
        ResultadoBarcodeDto resultado = new ResultadoBarcodeDto();
        resultado.setDisponible(true);
        resultado.setEncontrado(cache.isEncontrado());
        resultado.setOrigen("cache");

        if (cache.isEncontrado()) {
            resultado.setSugerencia(new ProductoSugeridoDto(
                    cache.getNombre(),
                    cache.getMarca(),
                    cache.getCategoria(),
                    cache.getContenido(),
                    cache.getImagenUrl()));
            resultado.setMensaje("Producto encontrado en la caché local. Revisa los datos antes de guardar.");
        } else {
            resultado.setMensaje("No encontramos este código en Open Food Facts. Completa los datos manualmente.");
        }

        return resultado;
    }

    private ResultadoBarcodeDto guardarNoEncontrado(String codigoBarras, String origen) {
        ProductoBarcodeCache cache = new ProductoBarcodeCache();
        cache.setCodigoBarras(codigoBarras);
        cache.setEncontrado(false);
        cache.setFechaConsulta(OffsetDateTime.now());
        repositorioCache.save(cache);

        ResultadoBarcodeDto resultado = new ResultadoBarcodeDto();
        resultado.setDisponible(true);
        resultado.setEncontrado(false);
        resultado.setOrigen(origen);
        resultado.setMensaje("No encontramos este código en Open Food Facts. "
                + "Completa el nombre y los demás datos manualmente.");
        return resultado;
    }

    private void guardarEnCache(String codigoBarras, boolean encontrado,
                                ProductoSugeridoDto sugerencia) {
        ProductoBarcodeCache cache = new ProductoBarcodeCache();
        cache.setCodigoBarras(codigoBarras);
        cache.setEncontrado(encontrado);
        cache.setFechaConsulta(OffsetDateTime.now());

        if (sugerencia != null) {
            cache.setNombre(sugerencia.getNombre());
            cache.setMarca(sugerencia.getMarca());
            cache.setCategoria(sugerencia.getCategoria());
            cache.setContenido(sugerencia.getContenido());
            cache.setImagenUrl(sugerencia.getImagenUrl());
        }

        repositorioCache.save(cache);
    }

    private ResultadoBarcodeDto noDisponible(String mensaje) {
        ResultadoBarcodeDto resultado = new ResultadoBarcodeDto();
        resultado.setDisponible(false);
        resultado.setEncontrado(false);
        resultado.setOrigen("ninguno");
        resultado.setMensaje(mensaje);
        return resultado;
    }

    /**
     * Traduce las categorías de Open Food Facts (en inglés) a las categorías
     * que ya existen en el desplegable del sistema.
     *
     * Se comparan palabras completas para evitar falsos positivos como
     * "Petit-déjeuners" (que contiene "pet" pero es un desayuno).
     */
    private String mapearCategoria(String texto) {
        String t = texto == null ? "" : texto.toLowerCase();

        if (contiene(t, "beverage", "drink", "juice", "water", "soda", "coffee",
                "tea", "beer", "wine", "energydrink", "bebida")) {
            return "Bebidas";
        }
        if (contiene(t, "cosmetic", "shampoo", "soap", "toothpaste", "deodorant",
                "perfume", "hygiene", "beauty", "makeup", "cosmetico")) {
            return "Cuidado personal";
        }
        if (contiene(t, "cleaning", "detergent", "laundry", "disinfect",
                "limpieza", "detergente")) {
            return "Aseo y limpieza";
        }
        if (contiene(t, "pets", "pet food", "petfood", "dog food", "dogfood",
                "cat food", "catfood", "animal feed", "animal food", "mascota")) {
            return "Mascotas";
        }
        if (contiene(t, "electronic", "computer", "phone", "battery",
                "television", "audio", "tecnolog")) {
            return "Tecnología";
        }
        if (contiene(t, "appliance", "electrodom")) {
            return "Electrodomésticos";
        }
        if (contiene(t, "hardware", "tool", "paint", "construction", "ferreter")) {
            return "Ferretería";
        }
        if (contiene(t, "furniture", "kitchen", "garden", "hogar")) {
            return "Hogar";
        }
        if (contiene(t, "toy", "game", "puzzle", "juguete")) {
            return "Juguetes";
        }
        if (contiene(t, "clothing", "apparel", "shoe", "textile", "ropa")) {
            return "Ropa y calzado";
        }
        if (contiene(t, "stationery", "paper", "office", "papeleria")) {
            return "Papelería";
        }
        if (contiene(t, "sport", "fitness", "deporte")) {
            return "Deportes";
        }
        if (contiene(t, "health", "medicine", "supplement", "pharma", "salud")) {
            return "Salud";
        }
        if (contiene(t, "food", "snack", "dairy", "meat", "cereal", "bread",
                "fruit", "vegetable", "chocolate", "sauce", "rice", "pasta",
                "oil", "sugar", "flour", "condiment", "breakfast", "spread",
                "alimento")) {
            return "Alimentos";
        }

        return "Otros";
    }

    /**
     * Busca palabras completas (singular o plural) dentro del texto,
     * sin distinguir mayúsculas.
     */
    private boolean contiene(String texto, String... palabras) {
        for (String palabra : palabras) {
            Pattern patron = Pattern.compile(
                    "(?i)\\b(?:" + Pattern.quote(palabra) + "s?)\\b");
            if (patron.matcher(texto).find()) {
                return true;
            }
        }
        return false;
    }

    private String primerTexto(String... valores) {
        for (String valor : valores) {
            if (!esVacio(valor)) {
                return valor;
            }
        }
        return null;
    }

    private boolean esVacio(String valor) {
        return valor == null || valor.isBlank();
    }

    private String limpiar(String valor, int maximo) {
        if (esVacio(valor)) {
            return null;
        }

        String limpio = valor.trim().replaceAll("\\s+", " ");

        if (limpio.length() > maximo) {
            limpio = limpio.substring(0, maximo);
        }

        return limpio;
    }
}
