package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.Servicio.RecuperacionServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Recuperación de contraseña: contrato público de los dos pasos. */
class Controlador_RecuperacionTest {

    private static class RecuperacionServicioFalso extends RecuperacionServicio {

        RuntimeException errorSolicitar;
        RuntimeException errorVerificar;
        String codigoRecibido;
        String claveRecibida;

        RecuperacionServicioFalso() {
            super(null, null, null, null, null);
        }

        @Override
        public void solicitar(String correo, String ip) {
            if (errorSolicitar != null) {
                throw errorSolicitar;
            }
        }

        @Override
        public void verificar(String correo, String codigo, String contrasena) {
            if (errorVerificar != null) {
                throw errorVerificar;
            }
            this.codigoRecibido = codigo;
            this.claveRecibida = contrasena;
        }
    }

    private RecuperacionServicioFalso servicio;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        servicio = new RecuperacionServicioFalso();
        mvc = MockMvcBuilders
                .standaloneSetup(new Controlador_Recuperacion(servicio))
                .build();
    }

    @Test
    void respondeIgualAunqueElCorreoNoExista() throws Exception {

        mvc.perform(post("/api/recuperacion/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"nadie@tienda.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void rechazaUnCorreoInvalido() throws Exception {

        servicio.errorSolicitar =
                new IllegalArgumentException("Escribe un correo electrónico válido");

        mvc.perform(post("/api/recuperacion/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escribe un correo electrónico válido"));
    }

    @Test
    void cambiaLaContrasenaConElCodigo() throws Exception {

        mvc.perform(post("/api/recuperacion/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"ana@tienda.test\","
                                + "\"codigo\":\"123456\",\"contrasena\":\"Clave2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void avisaCuandoElCodigoVenciO() throws Exception {

        servicio.errorVerificar =
                new IllegalArgumentException("El código venció. Pide uno nuevo.");

        mvc.perform(post("/api/recuperacion/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"ana@tienda.test\","
                                + "\"codigo\":\"000000\",\"contrasena\":\"Clave2026\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("El código venció. Pide uno nuevo."));
    }

    @Test
    void avisaCuandoNoHayCorreoConfigurado() throws Exception {

        servicio.errorSolicitar = new IllegalStateException(
                "El envío de correos no está configurado. Falta MAIL_PASSWORD.");

        mvc.perform(post("/api/recuperacion/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"ana@tienda.test\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").exists());
    }
}
