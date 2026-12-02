package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.RegistroDto;
import com.invenplay.demo.BD.RegistroRequest;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Servicio.RegistroLimiteServicio;
import com.invenplay.demo.Servicio.RegistroServicio;
import com.invenplay.demo.config.SesionServicio;
import com.invenplay.demo.config.SesionUnicaServicio;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registro público de cuentas de empresa.
 *
 * <p>Es el único endpoint que crea usuarios sin sesión de administrador. Crea
 * siempre el rol {@code Empresa}: empleados y vendedores se siguen creando
 * desde el panel de administración. Al terminar deja la sesión iniciada para
 * que la persona entre directo a su panel.</p>
 */
@RestController
@RequestMapping("/api/registro")
public class Controlador_Registro {

    private static final Logger registro = LoggerFactory.getLogger(Controlador_Registro.class);

    @Autowired
    private RegistroServicio registroServicio;

    @Autowired
    private RegistroLimiteServicio limite;

    @Autowired
    private SesionServicio sesionServicio;

    @Autowired
    private SesionUnicaServicio sesionUnica;

    @PostMapping
    public ResponseEntity<?> registrar(@RequestBody RegistroRequest solicitud,
                                       HttpServletRequest request,
                                       HttpServletResponse response) {

        String ip = request.getRemoteAddr();

        if (!limite.permitido(ip)) {
            registro.warn("Registro bloqueado por límite de intentos desde {}", ip);

            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of(
                    "success", false,
                    "message", "Se crearon varias cuentas desde esta conexión. "
                            + "Espera un rato o escríbenos por WhatsApp."));
        }

        Usuario usuario = registroServicio.registrar(
                solicitud, ip, request.getHeader("User-Agent"));

        limite.registrar(ip);

        // Sesión iniciada de una vez: la persona cae en su panel, no en el
        // formulario de login.
        sesionServicio.construir(usuario).ifPresent(identidad -> {
            sesionServicio.iniciar(request, response, identidad);
            sesionUnica.registrar(usuario.getIdUsuario(), request.getSession(false));
        });

        int dias = registroServicio.getDiasPrueba();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", dias > 0
                ? "¡Cuenta creada! Tienes " + dias + " días de prueba."
                : "¡Cuenta creada! Ya puedes comprar tu suscripción.");
        respuesta.put("usuario", RegistroDto.de(usuario, dias));

        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    /* ---------------------------------------------------------
       Errores
       --------------------------------------------------------- */

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> manejarValidacion(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", error.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> manejarDuplicado(DataIntegrityViolationException error) {
        registro.error("Choque de datos al registrar una cuenta", error);

        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "success", false,
                "message", "Ya existe una cuenta con ese correo o NIT"));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<?> manejarNoDisponible(IllegalStateException error) {
        registro.error("No se pudo registrar la cuenta: {}", error.getMessage());

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "success", false,
                "message", "El registro no está disponible en este momento. "
                        + "Escríbenos por WhatsApp."));
    }
}
