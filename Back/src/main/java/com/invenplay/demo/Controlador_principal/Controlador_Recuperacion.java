package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.RecuperacionRequest;
import com.invenplay.demo.BD.VerificacionRecuperacionRequest;
import com.invenplay.demo.Servicio.RecuperacionServicio;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Recuperación de contraseña con código por correo. Público: no requiere
 * sesión, pero está limitado por IP y por correo.
 */
@RestController
@RequestMapping("/api/recuperacion")
public class Controlador_Recuperacion {

    private static final Logger registro =
            LoggerFactory.getLogger(Controlador_Recuperacion.class);

    private final RecuperacionServicio recuperacionServicio;

    public Controlador_Recuperacion(RecuperacionServicio recuperacionServicio) {
        this.recuperacionServicio = recuperacionServicio;
    }

    @PostMapping("/solicitar")
    public ResponseEntity<?> solicitar(@RequestBody RecuperacionRequest solicitud,
                                       HttpServletRequest peticion) {

        recuperacionServicio.solicitar(
                solicitud != null ? solicitud.correo() : null,
                ipDe(peticion));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message",
                "Si el correo está registrado, te enviamos un código. "
                + "Revisa también la carpeta de spam.");
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/verificar")
    public ResponseEntity<?> verificar(
            @RequestBody VerificacionRecuperacionRequest solicitud) {

        recuperacionServicio.verificar(
                solicitud.correo(),
                solicitud.codigo(),
                solicitud.contrasena());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Contraseña actualizada. Ya puedes iniciar sesión."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> manejarDatos(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", error.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<?> manejarEstado(IllegalStateException error) {

        String mensaje = error.getMessage() == null
                ? "No se pudo completar la solicitud"
                : error.getMessage();

        HttpStatus estado = mensaje.startsWith("Demasiadas")
                ? HttpStatus.TOO_MANY_REQUESTS
                : HttpStatus.SERVICE_UNAVAILABLE;

        registro.warn("Recuperación de contraseña: {}", mensaje);

        return ResponseEntity.status(estado).body(Map.of(
                "success", false,
                "message", mensaje));
    }

    private String ipDe(HttpServletRequest peticion) {

        String reenviada = peticion.getHeader("X-Forwarded-For");

        if (reenviada != null && !reenviada.isBlank()) {
            return reenviada.split(",")[0].trim();
        }

        return peticion.getRemoteAddr();
    }
}
