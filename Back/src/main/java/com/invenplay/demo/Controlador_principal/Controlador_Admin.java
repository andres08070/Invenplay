package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.UsuarioAdminDto;
import com.invenplay.demo.BD.UsuarioAdminRequest;
import com.invenplay.demo.Servicio.AdminServicio;
import com.invenplay.demo.config.SesionActual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Endpoints del panel de administración: usuarios, roles, estados y
 * ajuste manual de la suscripción.
 */
@RestController
@RequestMapping("/api/admin")
public class Controlador_Admin {

    private static final Logger log = LoggerFactory.getLogger(Controlador_Admin.class);

    @Autowired
    private AdminServicio adminServicio;

    @Autowired
    private SesionActual sesionActual;

    @GetMapping("/usuarios")
    public ResponseEntity<?> listarUsuarios(
            @RequestParam(name = "incluirInactivos", defaultValue = "false")
            boolean incluirInactivos) {

        List<UsuarioAdminDto> usuarios = adminServicio.listarUsuarios(incluirInactivos);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("usuarios", usuarios);
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/usuarios")
    public ResponseEntity<?> crearUsuario(@RequestBody UsuarioAdminRequest solicitud) {
        UsuarioAdminDto usuario = adminServicio.crearUsuario(solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Usuario creado correctamente");
        respuesta.put("usuario", usuario);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @PutMapping("/usuarios/{idUsuario}")
    public ResponseEntity<?> actualizarUsuario(
            @PathVariable Integer idUsuario,
            @RequestBody UsuarioAdminRequest solicitud) {

        UsuarioAdminDto usuario = adminServicio.actualizarUsuario(
                idUsuario, solicitud, sesionActual.idUsuario());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Usuario actualizado correctamente");
        respuesta.put("usuario", usuario);
        return ResponseEntity.ok(respuesta);
    }

    @DeleteMapping("/usuarios/{idUsuario}")
    public ResponseEntity<?> eliminarUsuario(@PathVariable Integer idUsuario) {
        adminServicio.inactivarUsuario(idUsuario, sesionActual.idUsuario());
        return ResponseEntity.ok(
                Map.of("success", true, "message", "Cuenta inactivada correctamente")
        );
    }

    /**
     * Borra la cuenta de la base. Solo para limpieza del administrador: no se
     * puede deshacer. La vía normal es inactivar (el DELETE de arriba).
     */
    @DeleteMapping("/usuarios/{idUsuario}/definitivo")
    public ResponseEntity<?> eliminarUsuarioDefinitivo(
            @PathVariable Integer idUsuario) {

        adminServicio.eliminarUsuarioDefinitivo(
                idUsuario, sesionActual.idUsuario());

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Cuenta eliminada definitivamente"));
    }

    @PutMapping("/usuarios/{idUsuario}/rol")
    public ResponseEntity<?> cambiarRol(
            @PathVariable Integer idUsuario,
            @RequestBody Map<String, String> body) {

        UsuarioAdminDto usuario = adminServicio.cambiarRol(
                idUsuario, body.get("rol"), sesionActual.idUsuario());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Rol actualizado correctamente");
        respuesta.put("usuario", usuario);
        return ResponseEntity.ok(respuesta);
    }

    @PutMapping("/usuarios/{idUsuario}/estado")
    public ResponseEntity<?> cambiarEstado(
            @PathVariable Integer idUsuario,
            @RequestBody Map<String, String> body) {

        UsuarioAdminDto usuario = adminServicio.cambiarEstado(
                idUsuario, body.get("estado"), sesionActual.idUsuario());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Estado actualizado correctamente");
        respuesta.put("usuario", usuario);
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Cierra la sesión activa de un usuario. Si no tiene ninguna, responde
     * igualmente con el detalle.
     */
    @PostMapping("/usuarios/{idUsuario}/cerrar-sesion")
    public ResponseEntity<?> cerrarSesion(@PathVariable Integer idUsuario) {
        int cerradas = adminServicio.cerrarSesion(
                idUsuario, sesionActual.idUsuario());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("sesionesCerradas", cerradas);
        respuesta.put("message", cerradas > 0
                ? "Sesión cerrada correctamente"
                : "El usuario no tenía una sesión activa");
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Suma o resta días a la suscripción del usuario.
     * Cuerpo: { "dias": 30 } o { "dias": -15 }
     */
    @PostMapping("/usuarios/{idUsuario}/suscripcion")
    public ResponseEntity<?> ajustarSuscripcion(
            @PathVariable Integer idUsuario,
            @RequestBody Map<String, Object> body) {

        Integer dias = leerEntero(body.get("dias"));
        UsuarioAdminDto usuario = adminServicio.ajustarSuscripcion(idUsuario, dias);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", dias > 0
                ? "Se sumaron " + dias + " días a la suscripción"
                : "Se restaron " + Math.abs(dias) + " días a la suscripción");
        respuesta.put("usuario", usuario);
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/roles")
    public ResponseEntity<?> listarRoles() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("roles", adminServicio.listarRoles());
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Empresas disponibles para asociar empleados, con el número de
     * empleados que ya tiene cada una.
     */
    @GetMapping("/empresas")
    public ResponseEntity<?> listarEmpresas() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("empresas", adminServicio.listarEmpresas());
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/estados")
    public ResponseEntity<?> listarEstados() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("estados", adminServicio.listarEstadosUsuario());
        return ResponseEntity.ok(respuesta);
    }

    private Integer leerEntero(Object valor) {
        if (valor instanceof Number numero) {
            return numero.intValue();
        }
        if (valor instanceof String texto) {
            try {
                return Integer.valueOf(texto.trim());
            } catch (NumberFormatException ignored) {
                // Se responde con el error de validación de abajo
            }
        }
        throw new IllegalArgumentException("Indica cuántos días sumar o restar");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> manejarValidacion(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", error.getMessage())
        );
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<?> manejarNoEncontrado(NoSuchElementException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("success", false, "message", error.getMessage())
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> manejarIntegridad(DataIntegrityViolationException error) {

        // La causa real queda en el log: el mensaje al panel es genérico para
        // no exponer nombres de tablas ni detalles del esquema.
        log.warn("No se pudo completar la operación por integridad de datos: {}",
                error.getMostSpecificCause().getMessage());

        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "success", false,
                "message", "La cuenta tiene datos asociados (locales, vendedores o ventas). "
                        + "Inactívala o elimina primero sus dependientes"
        ));
    }
}
