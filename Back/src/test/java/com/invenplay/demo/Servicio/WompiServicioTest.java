package com.invenplay.demo.Servicio;

import com.invenplay.demo.config.WompiConfiguracion;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica la criptografía de la integración con Wompi: si el hash no
 * coincide, el checkout o el webhook fallan en producción.
 *
 * <p>La firma de integridad usa el ejemplo publicado por Wompi. Para el
 * evento, el checksum del ejemplo de su documentación no corresponde al
 * cuerpo que ellos mismos publican, así que aquí se usa un valor calculado
 * aparte con SHA-256 sobre el cuerpo de prueba (PowerShell / .NET), como
 * verificación cruzada.</p>
 */
class WompiServicioTest {

    private static final String SECRETO_INTEGRIDAD =
            "prod_integrity_Z5mMke9x0k8gpErbDqwrJXMqsI6SFli6";

    private static final String SECRETO_EVENTOS =
            "prod_events_OcHnIzeBl5socpwByQ4hA52Em3USQ93Z";

    private final JsonMapper mapper = JsonMapper.builder().build();

    private WompiServicio servicio(String secretoEventos) {
        WompiConfiguracion configuracion = new WompiConfiguracion(
                "pub_test_prueba",
                SECRETO_INTEGRIDAD,
                secretoEventos,
                "prv_test_prueba",
                "https://checkout.wompi.co/p/",
                "https://sandbox.wompi.co/v1",
                "http://localhost:8080/empresa",
                30);

        return new WompiServicio(configuracion, mapper);
    }

    @Test
    void firmaDeIntegridadCoincideConElEjemploDeWompi() {

        WompiServicio wompi = servicio(SECRETO_EVENTOS);

        String firma = wompi.firmaIntegridad(
                "sk8-438k4-xmxm392-sn2m", 2490000L, "COP", null);

        assertEquals(
                "37c8407747e595535433ef8f6a811d853cd943046624a0ec04662b17bbf33bf5",
                firma);
    }

    @Test
    void firmaDeIntegridadIncluyeLaExpiracion() {

        WompiServicio wompi = servicio(SECRETO_EVENTOS);

        String sinExpiracion = wompi.firmaIntegridad(
                "sk8-438k4-xmxm392-sn2m", 2490000L, "COP", null);

        String conExpiracion = wompi.firmaIntegridad(
                "sk8-438k4-xmxm392-sn2m", 2490000L, "COP",
                "2023-06-09T20:28:50.000Z");

        assertFalse(sinExpiracion.equals(conExpiracion));
    }

    @Test
    void validaElEventoDeEjemploDeWompi() {

        WompiServicio wompi = servicio(SECRETO_EVENTOS);

        String json = """
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "1234-1610641025-49201",
                      "amount_in_cents": 4490000,
                      "reference": "MZQ3X2DE2SMX",
                      "customer_email": "juan.perez@gmail.com",
                      "currency": "COP",
                      "payment_method_type": "NEQUI",
                      "redirect_url": "https://mitienda.com.co/pagos/redireccion",
                      "status": "APPROVED",
                      "shipping_address": null,
                      "payment_link_id": null,
                      "payment_source_id": null
                    }
                  },
                  "environment": "prod",
                  "signature": {
                    "properties": [
                      "transaction.id",
                      "transaction.status",
                      "transaction.amount_in_cents"
                    ],
                    "checksum": "5A18EC5E8FDB7DF463E9F94774CBA8F583BA21BD04A09CEFF2EA68A4BC0AEFBE"
                  },
                  "timestamp": 1530291411,
                  "sent_at": "2018-07-20T16:45:05.000Z"
                }
                """;

        JsonNode evento = mapper.readTree(json);

        assertTrue(wompi.eventoValido(evento, null));
        assertTrue(wompi.eventoValido(evento, evento.path("signature")
                .path("checksum").asText()));
    }

    @Test
    void rechazaUnEventoConElMontoAlterado() {

        WompiServicio wompi = servicio(SECRETO_EVENTOS);

        String json = """
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "1234-1610641025-49201",
                      "amount_in_cents": 1000,
                      "reference": "MZQ3X2DE2SMX",
                      "status": "APPROVED"
                    }
                  },
                  "signature": {
                    "properties": [
                      "transaction.id",
                      "transaction.status",
                      "transaction.amount_in_cents"
                    ],
                    "checksum": "5A18EC5E8FDB7DF463E9F94774CBA8F583BA21BD04A09CEFF2EA68A4BC0AEFBE"
                  },
                  "timestamp": 1530291411
                }
                """;

        assertFalse(wompi.eventoValido(mapper.readTree(json), null));
    }

    @Test
    void rechazaElEventoSiElSecretoNoEsElCorrecto() {

        WompiServicio wompi = servicio("prod_events_OTRO_SECRETO");

        String json = """
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "1234-1610641025-49201",
                      "amount_in_cents": 4490000,
                      "status": "APPROVED"
                    }
                  },
                  "signature": {
                    "properties": [
                      "transaction.id",
                      "transaction.status",
                      "transaction.amount_in_cents"
                    ],
                    "checksum": "5A18EC5E8FDB7DF463E9F94774CBA8F583BA21BD04A09CEFF2EA68A4BC0AEFBE"
                  },
                  "timestamp": 1530291411
                }
                """;

        assertFalse(wompi.eventoValido(mapper.readTree(json), null));
    }

    @Test
    void armaLaUrlDeCheckoutConLosParametrosQueExigeWompi() {

        WompiServicio wompi = servicio(SECRETO_EVENTOS);

        String url = wompi.urlCheckout(
                "INV7-M3K2-9FQ2", 5000000L,
                "2026-12-01T20:30:00.000Z", "empresa@invenplay.test", 0L);

        assertTrue(url.startsWith("https://checkout.wompi.co/p/?"));
        assertTrue(url.contains("public-key=pub_test_prueba"));
        assertTrue(url.contains("amount-in-cents=5000000"));
        assertTrue(url.contains("reference=INV7-M3K2-9FQ2"));
        assertTrue(url.contains("currency=COP"));

        // Los dos puntos del nombre del parámetro no se codifican.
        assertTrue(url.contains("signature:integrity="));

        // La URL de retorno y el correo van codificados.
        assertTrue(url.contains("redirect-url=http%3A%2F%2Flocalhost%3A8080%2Fempresa"));
        assertTrue(url.contains("customer-data:email=empresa%40invenplay.test"));
        assertFalse(url.contains("tax-in-cents"));
    }
}
