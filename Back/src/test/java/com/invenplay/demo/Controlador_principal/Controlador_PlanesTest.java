package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.PlanDto;
import com.invenplay.demo.Servicio.PagoServicio;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El endpoint público de planes no toca base de datos en esta prueba: se
 * comprueba el contrato JSON que consume la página de inicio, incluido el
 * indicador de promoción.
 */
class Controlador_PlanesTest {

    /** Sustituto del servicio real. */
    private static class PagoServicioFalso extends PagoServicio {

        List<PlanDto> planes = List.of();

        PagoServicioFalso() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public List<PlanDto> planesDisponibles() {
            return planes;
        }
    }

    private PagoServicioFalso pagoServicio;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        pagoServicio = new PagoServicioFalso();
        mvc = MockMvcBuilders
                .standaloneSetup(new Controlador_Planes(pagoServicio))
                .build();
    }

    @Test
    void publicaLosPlanesConElIndicadorDePromocion() throws Exception {

        pagoServicio.planes = List.of(new PlanDto(
                1, 30,
                new BigDecimal("50000.00"), new BigDecimal("1666.67"),
                BigDecimal.ZERO, "1 mes", "Mensual",
                true, true, 1));

        mvc.perform(get("/api/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.planes[0].dias").value(30))
                .andExpect(jsonPath("$.planes[0].precio").value(50000.00))
                .andExpect(jsonPath("$.planes[0].promocion").value(true))
                .andExpect(jsonPath("$.planes[0].etiqueta").value("Mensual"));
    }

    @Test
    void respondeConArregloVacioSiNoHayPlanes() throws Exception {

        pagoServicio.planes = List.of();

        mvc.perform(get("/api/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.planes").isArray())
                .andExpect(jsonPath("$.planes").isEmpty());
    }
}
