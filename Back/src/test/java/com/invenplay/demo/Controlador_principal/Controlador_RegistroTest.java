package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.RegistroRequest;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Servicio.RegistroLimiteServicio;
import com.invenplay.demo.Servicio.RegistroServicio;
import com.invenplay.demo.config.SesionServicio;
import com.invenplay.demo.config.SesionUnicaServicio;
import com.invenplay.demo.config.UsuarioSesion;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba el registro público sin base de datos: códigos de respuesta y el
 * contrato JSON que consume la página /registro.
 */
class Controlador_RegistroTest {

    private static final String CUERPO = """
            {
              "nombreEmpresa": "Mi tienda",
              "correo": "duena@tienda.test",
              "telefono": "3001234567",
              "nit": "900123456-7",
              "contrasena": "ClaveSegura123",
              "aceptaTerminos": true,
              "aceptaDatos": true
            }
            """;

    private static class RegistroServicioFalso extends RegistroServicio {

        RuntimeException error;
        Usuario creado;

        RegistroServicioFalso() {
            super(null, null, null, null, null, 7, "2026-11-01", "2026-11-01");
        }

        @Override
        public Usuario registrar(RegistroRequest solicitud, String ip, String agente) {
            if (error != null) {
                throw error;
            }
            return creado;
        }
    }

    private static class SesionServicioFalso extends SesionServicio {

        SesionServicioFalso() {
            super(null, new HttpSessionSecurityContextRepository());
        }

        @Override
        public Optional<UsuarioSesion> construir(Usuario cuenta) {
            return Optional.of(new UsuarioSesion(
                    cuenta.getIdUsuario(), cuenta.getIdUsuario(), null,
                    cuenta.getNombreEmpresa(), cuenta.getNombreEmpresa(),
                    cuenta.getNit(), cuenta.getCorreo(), "Empresa", false,
                    cuenta.getFechaFinSuscripcion()));
        }

        @Override
        public void iniciar(HttpServletRequest request,
                            HttpServletResponse response,
                            UsuarioSesion usuario) {
            // En esta prueba no se abre una sesión real.
        }
    }

    private static class SesionUnicaFalsa extends SesionUnicaServicio {

        SesionUnicaFalsa() {
            super(null, null);
        }

        @Override
        public void registrar(Integer idUsuario, HttpSession sesion) {
            // Sin registro de sesiones en la prueba.
        }
    }

    private RegistroServicioFalso servicio;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {

        servicio = new RegistroServicioFalso();

        Usuario usuario = new Usuario();
        usuario.setIdUsuario(9);
        usuario.setNombreEmpresa("Mi tienda");
        usuario.setCorreo("duena@tienda.test");
        usuario.setNit("900123456-7");
        usuario.setFechaFinSuscripcion(OffsetDateTime.now().plusDays(7));
        servicio.creado = usuario;

        Controlador_Registro controlador = new Controlador_Registro();
        ReflectionTestUtils.setField(controlador, "registroServicio", servicio);
        ReflectionTestUtils.setField(controlador, "limite", new RegistroLimiteServicio());
        ReflectionTestUtils.setField(controlador, "sesionServicio", new SesionServicioFalso());
        ReflectionTestUtils.setField(controlador, "sesionUnica", new SesionUnicaFalsa());

        mvc = MockMvcBuilders.standaloneSetup(controlador).build();
    }

    @Test
    void creaLaCuentaYDevuelveLosDatos() throws Exception {

        mvc.perform(post("/api/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.usuario.correo").value("duena@tienda.test"))
                .andExpect(jsonPath("$.usuario.diasPrueba").value(7));
    }

    @Test
    void informaCuandoElCorreoYaExiste() throws Exception {

        servicio.error = new IllegalArgumentException(
                "Ya existe una cuenta con ese correo. Inicia sesión o usa otro.");

        mvc.perform(post("/api/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(
                        "Ya existe una cuenta con ese correo. Inicia sesión o usa otro."));
    }

    @Test
    void responde409SiLaBaseRechazaUnDuplicado() throws Exception {

        servicio.error = new DataIntegrityViolationException("duplicado");

        mvc.perform(post("/api/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isConflict());
    }

    @Test
    void bloqueaMuchosRegistrosDesdeLaMismaIp() throws Exception {

        for (int intento = 1; intento <= 5; intento++) {
            mvc.perform(post("/api/registro")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(CUERPO))
                    .andExpect(status().isCreated());
        }

        mvc.perform(post("/api/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO))
                .andExpect(status().isTooManyRequests());
    }
}
