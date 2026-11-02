package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.CambioContrasenaRequest;
import com.invenplay.demo.BD.PerfilRequest;
import com.invenplay.demo.BD.ResumenInventarioDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.UsuarioCredencialesDto;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.EmpresaUtil;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.Servicio.PerfilServicio;
import com.invenplay.demo.Servicio.RecuperacionServicio;
import com.invenplay.demo.Servicio.ContrasenaServicio;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired; // 1. Importar Autowired
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class Controlador_Principal {

    private static final Logger LOG =
            LoggerFactory.getLogger(Controlador_Principal.class);

    // 2. Inyectar el repositorio correctamente
    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private InventarioServicio inventarioServicio;

    @Autowired
    private PerfilServicio perfilServicio;

    @Autowired
    private RecuperacionServicio recuperacionServicio;

    @Autowired
    private ContrasenaServicio contrasenaServicio;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials) {

        String email = credentials.get("email");
        String password = credentials.get("password");
        String rol = credentials.get("rol");

        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                Map.of("success", false, "message", "Correo y contraseña son obligatorios")
            );
        }

        Optional<UsuarioCredencialesDto> usuario =
                repositorioUsuario.findCorreoYContrasenaByCorreo(email);

        // Un solo mensaje para ambos casos (correo no existe o contraseña incorrecta)
        if (usuario.isEmpty()
                || !contrasenaServicio.coincide(password, usuario.get().getContrasena())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                Map.of("success", false, "message", "Correo o contraseña incorrectos")
            );
        }
        if (!usuario.get().getRol().getNombre().equals(rol)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                Map.of("success", false, "message", "Rol no correspondiente")
            );
        }

        Optional<Usuario> usuarioB =
                repositorioUsuario.findByIdUsuario(usuario.get().getId());

        // Migración transparente: si la cuenta aún tiene la contraseña en
        // texto plano, se reemplaza por su hash en el primer acceso correcto.
        usuarioB.filter(u -> !contrasenaServicio.esHash(u.getContrasena()))
                .ifPresent(u -> {
                    u.setContrasena(contrasenaServicio.hashear(password));
                    repositorioUsuario.save(u);
                });

        Integer idUsuario = usuario.get().getId();
        Usuario cuenta = usuarioB.orElse(null);

        // El empleado opera con los datos de su empresa: inventario, ventas,
        // reportes y suscripción pertenecen a la empresa asociada.
        Usuario empresa = cuenta != null && cuenta.getEmpresa() != null
                ? cuenta.getEmpresa()
                : cuenta;
        Integer idEmpresa = empresa != null ? empresa.getIdUsuario() : idUsuario;

        // Resumen del inventario que se muestra en el dashboard
        ResumenInventarioDto resumen = inventarioServicio.obtenerResumen(idEmpresa);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "¡Inicio de sesión exitoso!");
        String nit = empresa != null && empresa.getNit() != null
                ? empresa.getNit()
                : "";

        respuesta.put("idUsuario", idUsuario);
        respuesta.put("idEmpresa", idEmpresa);
        respuesta.put("nombre", cuenta != null ? cuenta.getNombreEmpresa() : "");
        respuesta.put("nombreEmpresa", empresa != null ? empresa.getNombreEmpresa() : "");
        respuesta.put("nit", nit);
        respuesta.put("empresaPrefijo", EmpresaUtil.prefijo(nit, idEmpresa));
        respuesta.put("email", usuario.get().getCorreo());
        respuesta.put("rol", usuario.get().getRol().getNombre());
        respuesta.put("suscripcionHeredada", cuenta != null && cuenta.getEmpresa() != null);

        // Fecha de fin de suscripción. El frontend la usa para mostrar el
        // tiempo restante y bloquear las secciones cuando llega a 0.
        String fechaFinSuscripcion = empresa != null
                ? Optional.ofNullable(empresa.getFechaFinSuscripcion())
                        .map(fecha -> fecha.toString())
                        .orElse(null)
                : null;

        respuesta.put("fechaExpiracion", fechaFinSuscripcion);
        respuesta.put("resumen", resumen);

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Devuelve la fecha de fin de suscripción del usuario para que el
     * dashboard pueda mostrar el tiempo restante y bloquear las secciones
     * cuando llegue a 0, incluso si la suscripción se renueva sin re-login.
     */
    @GetMapping("/suscripcion/{idUsuario}")
    public ResponseEntity<?> obtenerSuscripcion(@PathVariable Integer idUsuario) {
        Optional<Usuario> usuario = repositorioUsuario.findByIdUsuario(idUsuario);

        if (usuario.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("success", false, "message", "Usuario no encontrado")
            );
        }

        Usuario datos = usuario.get();
        // Si es un empleado, la suscripción efectiva es la de su empresa.
        Usuario empresa = datos.getEmpresa() != null ? datos.getEmpresa() : datos;

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("idEmpresa", empresa.getIdUsuario());
        respuesta.put("fechaExpiracion", empresa.getFechaFinSuscripcion() != null
                ? empresa.getFechaFinSuscripcion().toString()
                : null);

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Edita el nombre de la empresa y el correo del usuario.
     */
    @PutMapping("/perfil")
    public ResponseEntity<?> actualizarPerfil(@RequestBody PerfilRequest solicitud) {
        try {
            Map<String, Object> perfil = perfilServicio.actualizarPerfil(solicitud);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Perfil actualizado correctamente");
            respuesta.put("perfil", perfil);
            return ResponseEntity.ok(respuesta);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Cambia la contraseña verificando primero la contraseña actual.
     */
    @PutMapping("/contrasena")
    public ResponseEntity<?> cambiarContrasena(
            @RequestBody CambioContrasenaRequest solicitud) {
        try {
            perfilServicio.cambiarContrasena(solicitud);
            return ResponseEntity.ok(
                Map.of("success", true, "message", "Contraseña actualizada correctamente")
            );
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Envía un enlace de recuperación si el correo está registrado. La
     * respuesta es la misma exista o no la cuenta para no revelar datos.
     */
    @PostMapping("/recuperar")
    public ResponseEntity<?> recuperar(@RequestBody Map<String, String> body) {
        String correo = body.get("correo");
        try {
            recuperacionServicio.enviarRecuperacion(correo);
            return ResponseEntity.ok(
                Map.of("success", true, "message", "Si el correo está registrado, recibirás un enlace para restablecer tu contraseña")
            );
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", e.getMessage())
            );
        } catch (MailException | IllegalStateException e) {
            LOG.error("No se pudo enviar el correo de recuperación", e);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(
                Map.of("success", false, "message", "No se pudo enviar el correo. Intenta nuevamente en unos minutos")
            );
        }
    }

    /**
     * Aplica la nueva contraseña usando el token del enlace enviado por
     * correo. El token queda invalidado después de usarse.
     */
    @PostMapping("/restablecer")
    public ResponseEntity<?> restablecer(@RequestBody Map<String, String> body) {
        String token = body.get("token");
        String nuevaContrasena = body.get("nuevaContrasena");
        try {
            recuperacionServicio.restablecer(token, nuevaContrasena);
            return ResponseEntity.ok(
                Map.of("success", true, "message", "Contraseña restablecida correctamente")
            );
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", e.getMessage())
            );
        }
    }
}

