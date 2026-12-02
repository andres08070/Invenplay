package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.CrearCuentaEquipoRequest;
import com.invenplay.demo.BD.CuentaEquipoDto;
import com.invenplay.demo.BD.EstadoEquipoDto;
import com.invenplay.demo.Servicio.EmpresaEquipoServicio;
import com.invenplay.demo.config.SesionActual;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Primeros pasos de la empresa: estado del equipo y creación del primer local
 * y del primer vendedor, con la membresía vencida bloqueando la creación.
 */
class Controlador_Empresa_EquipoTest {

    private static final String CUERPO = """
            {
              "nombre": "Sede Centro",
              "correo": "centro@tienda.test",
              "telefono": "3001234567",
              "contrasena": "ClaveSegura123"
            }
            """;

    private static class EquipoServicioFalso extends EmpresaEquipoServicio {

        RuntimeException error;
        EstadoEquipoDto estado = new EstadoEquipoDto(
                true, 7, false, null, null, false, true, 0, 1, true, 0);

        EquipoServicioFalso() {
            super(null, null, null, null, null, null);
        }

        @Override
        public EstadoEquipoDto estado(Integer idEmpresa) {
            if (error != null) {
                throw error;
            }
            return estado;
        }

        @Override
        public CuentaEquipoDto crearLocal(Integer idEmpresa,
                                          CrearCuentaEquipoRequest solicitud) {
            if (error != null) {
                throw error;
            }
            return new CuentaEquipoDto(21, solicitud.nombre(), solicitud.correo(), "Empleado");
        }

        @Override
        public java.util.List<CuentaEquipoDto> vendedores(Integer idEmpresa, Integer idLocal) {
            if (error != null) {
                throw error;
            }
            return java.util.List.of(
                    new CuentaEquipoDto(22, "Ana", "ana@tienda.test", "Vendedor"));
        }

        @Override
        public void inactivarVendedor(Integer idEmpresa, Integer idLocal,
                                      Integer idVendedor) {
            if (error != null) {
                throw error;
            }
        }

        @Override
        public CuentaEquipoDto crearVendedor(Integer idEmpresa, Integer idLocal,
                                             CrearCuentaEquipoRequest solicitud) {
            if (error != null) {
                throw error;
            }
            return new CuentaEquipoDto(22, solicitud.nombre(), solicitud.correo(), "Vendedor");
        }
    }

    private static class SesionFalsa extends SesionActual {
        @Override
        public Integer idEmpresa() {
            return 7;
        }
    }

    private EquipoServicioFalso servicio;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {

        servicio = new EquipoServicioFalso();

        Controlador_Empresa_Equipo controlador = new Controlador_Empresa_Equipo();
        ReflectionTestUtils.setField(controlador, "equipoServicio", servicio);
        ReflectionTestUtils.setField(controlador, "sesionActual", new SesionFalsa());

        mvc = MockMvcBuilders.standaloneSetup(controlador).build();
    }

    @Test
    void devuelveElEstadoDelEquipo() throws Exception {

        mvc.perform(get("/api/empresa/equipo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipo.suscripcionVigente").value(true))
                .andExpect(jsonPath("$.equipo.tieneLocal").value(false));
    }

    @Test
    void creaElPrimerLocal() throws Exception {

        mvc.perform(post("/api/empresa/equipo/local")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cuenta.rol").value("Empleado"))
                .andExpect(jsonPath("$.cuenta.correo").value("centro@tienda.test"));
    }

    @Test
    void listaLosVendedoresDelLocal() throws Exception {

        mvc.perform(get("/api/empresa/equipo/locales/5/vendedores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vendedores[0].correo").value("ana@tienda.test"))
                .andExpect(jsonPath("$.vendedores[0].rol").value("Vendedor"));
    }

    @Test
    void creaElPrimerVendedor() throws Exception {

        mvc.perform(post("/api/empresa/equipo/locales/5/vendedor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cuenta.rol").value("Vendedor"));
    }

    @Test
    void quitaUnVendedorDelLocal() throws Exception {

        mvc.perform(delete("/api/empresa/equipo/locales/5/vendedores/22"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void bloqueaLaCreacionSiLaMembresiaNoEstaVigente() throws Exception {

        servicio.error = new IllegalStateException(
                "Tu membresía no está activa. Compra días en la pestaña Suscripción.");

        mvc.perform(post("/api/empresa/equipo/local")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MEMBRESIA_INACTIVA"));
    }

    @Test
    void informaSiYaTieneLocal() throws Exception {

        servicio.error = new IllegalArgumentException(
                "La empresa ya tiene un local. Los siguientes se crean desde el "
                        + "panel de administración.");

        mvc.perform(post("/api/empresa/equipo/local")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
