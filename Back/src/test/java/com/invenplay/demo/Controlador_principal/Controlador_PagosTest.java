package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.EstadoPagoDto;
import com.invenplay.demo.BD.OrdenPagoDto;
import com.invenplay.demo.BD.PlanDto;
import com.invenplay.demo.Servicio.PagoServicio;
import com.invenplay.demo.Servicio.WompiServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.WompiConfiguracion;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba la capa HTTP de los pagos sin base de datos: bindings, códigos de
 * respuesta y, sobre todo, que el webhook no procese nada si la firma de
 * Wompi no coincide.
 */
class Controlador_PagosTest {

    private static final String SECRETO_EVENTOS = "test_events_PRUEBA123";
    private static final String SECRETO_INTEGRIDAD = "test_integrity_PRUEBA123";

    private final JsonMapper mapper = JsonMapper.builder().build();

    private final WompiConfiguracion configuracion = new WompiConfiguracion(
            "pub_test_prueba",
            SECRETO_INTEGRIDAD,
            SECRETO_EVENTOS,
            "",
            "https://checkout.wompi.co/p/",
            "https://sandbox.wompi.co/v1",
            "http://localhost:8080/empresa",
            30);

    private final WompiServicio wompi = new WompiServicio(configuracion, mapper);

    /** Sustituto del servicio real: no toca base de datos ni Wompi. */
    private static class PagoServicioFalso extends PagoServicio {

        JsonNode evento;
        OrdenPagoDto orden;
        RuntimeException errorCrearOrden;
        List<PlanDto> planes = List.of();
        boolean habilitado = true;

        PagoServicioFalso() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public void procesarEvento(JsonNode cuerpo) {
            this.evento = cuerpo;
        }

        @Override
        public OrdenPagoDto crearOrden(Integer idEmpresa, Integer idPlan, String tipo) {
            if (errorCrearOrden != null) {
                throw errorCrearOrden;
            }
            return orden;
        }

        @Override
        public List<PlanDto> planesDisponibles() {
            return planes;
        }

        @Override
        public boolean pagosHabilitados() {
            return habilitado;
        }

        @Override
        public EstadoPagoDto estado(Integer idEmpresa, String referencia,
                                    String idTransaccion) {
            return new EstadoPagoDto(referencia, "APROBADO", 30, true,
                    "2027-01-01T00:00:00-05:00", "Pago aprobado.");
        }
    }

    private static class SesionFalsa extends SesionActual {
        @Override
        public Integer idEmpresa() {
            return 7;
        }
    }

    private PagoServicioFalso pagoServicio;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {

        pagoServicio = new PagoServicioFalso();

        Controlador_Pagos controlador = new Controlador_Pagos();
        ReflectionTestUtils.setField(controlador, "pagoServicio", pagoServicio);
        ReflectionTestUtils.setField(controlador, "wompi", wompi);
        ReflectionTestUtils.setField(controlador, "sesionActual", new SesionFalsa());

        mvc = MockMvcBuilders.standaloneSetup(controlador).build();
    }

    private String evento(String idTransaccion, String estado, long monto,
                          String checksum) {

        return """
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "%s",
                      "status": "%s",
                      "amount_in_cents": %d,
                      "reference": "INV7-ABC-1",
                      "payment_method_type": "PSE"
                    }
                  },
                  "signature": {
                    "properties": [
                      "transaction.id",
                      "transaction.status",
                      "transaction.amount_in_cents"
                    ],
                    "checksum": "%s"
                  },
                  "timestamp": 1700000000
                }
                """.formatted(idTransaccion, estado, monto, checksum);
    }

    private String checksumValido(String idTransaccion, String estado, long monto) {
        return WompiServicio.sha256Hex(
                idTransaccion + estado + monto + "1700000000" + SECRETO_EVENTOS)
                .toUpperCase();
    }

    @Test
    void procesaElEventoCuandoLaFirmaEsValida() throws Exception {

        String cuerpo = evento("tx-1", "APPROVED", 5000000,
                checksumValido("tx-1", "APPROVED", 5000000));

        mvc.perform(post("/api/pagos/wompi/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.received").value(true));

        assertNotNull(pagoServicio.evento, "El evento debió llegar al servicio");
    }

    @Test
    void rechazaElEventoConFirmaInvalidaYNoLoProcesa() throws Exception {

        String cuerpo = evento("tx-1", "APPROVED", 5000000, "0".repeat(64));

        mvc.perform(post("/api/pagos/wompi/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized());

        assertNull(pagoServicio.evento, "No debió procesarse un evento sin firma");
    }

    @Test
    void rechazaElEventoSiAlteranElMonto() throws Exception {

        // Firma calculada con 5.000.000 pero el cuerpo dice 1.000.
        String cuerpo = evento("tx-1", "APPROVED", 1000,
                checksumValido("tx-1", "APPROVED", 5000000));

        mvc.perform(post("/api/pagos/wompi/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized());

        assertNull(pagoServicio.evento);
    }

    @Test
    void creaLaOrdenYDevuelveLaUrlDeWompi() throws Exception {

        pagoServicio.orden = new OrdenPagoDto(
                "INV7-ABC-1", new BigDecimal("50000.00"), 5000000L, "COP",
                "https://checkout.wompi.co/p/?public-key=pub_test_prueba",
                "2026-12-01T20:30:00.000Z", "pub_test_prueba");

        mvc.perform(post("/api/pagos/orden")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPlan\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orden.referencia").value("INV7-ABC-1"))
                .andExpect(jsonPath("$.orden.montoCentavos").value(5000000));
    }

    @Test
    void responde503SiLosPagosNoEstanConfigurados() throws Exception {

        pagoServicio.errorCrearOrden =
                new IllegalStateException("Los pagos no están habilitados");

        mvc.perform(post("/api/pagos/orden")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPlan\":3}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void listaLosPlanesConLaBanderaDeHabilitado() throws Exception {

        pagoServicio.planes = List.of(new PlanDto(1, 30,
                new BigDecimal("50000.00"), new BigDecimal("1666.67"),
                BigDecimal.ZERO, "1 mes", "Mensual", false, true, 1));

        mvc.perform(get("/api/pagos/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habilitado").value(true))
                .andExpect(jsonPath("$.planes[0].dias").value(30));
    }

    @Test
    void consultaElEstadoDeUnaOrden() throws Exception {

        mvc.perform(get("/api/pagos/estado/INV7-ABC-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pago.referencia").value("INV7-ABC-1"))
                .andExpect(jsonPath("$.pago.aprobado").value(true));
    }
}
