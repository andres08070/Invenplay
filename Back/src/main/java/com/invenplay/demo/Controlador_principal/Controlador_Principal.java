package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.CambioContrasenaRequest;
import com.invenplay.demo.BD.PerfilRequest;
import com.invenplay.demo.BD.RegistroRequest;
import com.invenplay.demo.BD.ResumenInventarioDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.Servicio.IntentosLoginServicio;
import com.invenplay.demo.Servicio.PerfilServicio;
import com.invenplay.demo.Servicio.RecuperacionServicio;
import com.invenplay.demo.Servicio.RegistroServicio;
import com.invenplay.demo.Servicio.ContrasenaServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.SesionServicio;
import com.invenplay.demo.config.SesionUnicaServicio;
import com.invenplay.demo.config.UsuarioSesion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DeferredCsrfToken;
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

    @Autowired
    private SesionServicio sesionServicio;

    @Autowired
    private SesionUnicaServicio sesionUnica;

    @Autowired
    private SesionActual sesionActual;

    @Autowired
    private RegistroServicio registroServicio;

    @Autowired
    private IntentosLoginServicio intentosLogin;

    @Value("${server.servlet.session.cookie.name:JSESSIONID}")
    private String nombreCookieSesion;

    @Value("${server.servlet.session.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${server.servlet.session.cookie.same-site:Lax}")
    private String cookieSameSite;

    /**
     * Inicia sesión en el servidor. La respuesta incluye los datos de la
     * empresa efectiva (para un empleado, la de su empresa) y el resumen del
     * inventario.
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials,
                                   HttpServletRequest request,
                                   HttpServletResponse response) {

        String email = credentials.get("email");
        String password = credentials.get("password");
        String rol = credentials.get("rol");

        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                Map.of("success", false, "message", "Correo y contraseña son obligatorios")
            );
        }

        String claveIntentos = request.getRemoteAddr() + "|" + email.trim().toLowerCase();

        if (intentosLogin.estaBloqueado(claveIntentos)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of(
                    "success", false,
                    "message", "Demasiados intentos fallidos. Espera unos minutos e inténtalo de nuevo"
            ));
        }

        Optional<Usuario> cuentaOpt =
                repositorioUsuario.findConRelacionesPorCorreo(email.trim());

        // Un solo mensaje para ambos casos (correo no existe o contraseña incorrecta)
        if (cuentaOpt.isEmpty()
                || !contrasenaServicio.coincide(password, cuentaOpt.get().getContrasena())) {
            intentosLogin.registrarFallo(claveIntentos);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                Map.of("success", false, "message", "Correo o contraseña incorrectos")
            );
        }

        Usuario cuenta = cuentaOpt.get();

        // El rol que envía el formulario es solo una preferencia de la
        // interfaz: la autorización real sale de la base de datos.
        String rolReal = cuenta.getRol() != null ? cuenta.getRol().getNombre() : null;
        if (rol != null && !rol.isBlank()
                && (rolReal == null || !rol.equalsIgnoreCase(rolReal))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                Map.of("success", false, "message", "Rol no correspondiente")
            );
        }

        intentosLogin.limpiar(claveIntentos);

        // Migración transparente: si la cuenta aún tiene la contraseña en
        // texto plano, se reemplaza por su hash en el primer acceso correcto.
        if (!contrasenaServicio.esHash(cuenta.getContrasena())) {
            cuenta.setContrasena(contrasenaServicio.hashear(password));
            repositorioUsuario.save(cuenta);
        }

        Optional<UsuarioSesion> identidad = sesionServicio.construir(cuenta);

        if (identidad.isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "message", "La cuenta está inactiva o su empresa no está disponible"
            ));
        }

        UsuarioSesion usuario = identidad.get();

        // Una sola sesión activa por cuenta: si ya hay una abierta en otro
        // dispositivo, no se permite un segundo inicio de sesión.
        synchronized (sesionUnica) {
            if (sesionUnica.tieneSesionActiva(cuenta.getIdUsuario())) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        "success", false,
                        "codigo", "SESION_ACTIVA",
                        "message", "Esta cuenta ya tiene una sesión activa en otro "
                                + "dispositivo. Cierra sesión allí o espera a que caduque."
                ));
            }

            sesionServicio.iniciar(request, response, usuario);
            sesionUnica.registrar(cuenta.getIdUsuario(), request.getSession(false));
        }

        Map<String, Object> respuesta = respuestaSesion(usuario);
        respuesta.put("success", true);
        respuesta.put("message", "¡Inicio de sesión exitoso!");

        ResumenInventarioDto resumen =
                inventarioServicio.obtenerResumen(usuario.idEmpresa());
        respuesta.put("resumen", resumen);

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Registro público de una empresa. Crea la cuenta con rol Empresa, deja
     * la evidencia legal y la deja con la sesión iniciada.
     */
    @PostMapping("/registro")
    public ResponseEntity<?> registro(@RequestBody RegistroRequest solicitud,
                                      HttpServletRequest request,
                                      HttpServletResponse response) {
        try {
            Usuario cuenta = registroServicio.registrar(
                    solicitud,
                    request.getRemoteAddr(),
                    request.getHeader("User-Agent"));

            Optional<UsuarioSesion> identidad = sesionServicio.construir(cuenta);

            if (identidad.isEmpty()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "success", false,
                        "message", "La cuenta se creó pero no pudo iniciar sesión. "
                                + "Contacta al administrador"
                ));
            }

            UsuarioSesion usuario = identidad.get();
            sesionServicio.iniciar(request, response, usuario);
            sesionUnica.registrar(cuenta.getIdUsuario(), request.getSession(false));

            Map<String, Object> respuesta = respuestaSesion(usuario);
            respuesta.put("success", true);
            respuesta.put("message", "¡Cuenta creada! Ya puedes usar InvenPlay");
            respuesta.put("resumen",
                    inventarioServicio.obtenerResumen(usuario.idEmpresa()));

            return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage() == null
                            ? "No se pudo crear la cuenta"
                            : error.getMessage()
            ));
        }
    }

    /**
     * Bootstrap del token CSRF. El frontend debe llamar a este endpoint
     * antes de cualquier POST/PUT/DELETE y enviar el token en la cabecera
     * X-XSRF-TOKEN.
     */
    @GetMapping("/csrf")
    public ResponseEntity<?> csrf(HttpServletRequest request) {

        Object atributo = request.getAttribute(DeferredCsrfToken.class.getName());
        CsrfToken token = null;

        if (atributo instanceof DeferredCsrfToken diferido) {
            token = diferido.get();
        } else if (atributo instanceof CsrfToken directo) {
            token = directo;
        }

        if (token == null) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    Map.of("success", false, "message", "No se pudo generar el token CSRF")
            );
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("token", token.getToken());
        respuesta.put("headerName", token.getHeaderName());
        respuesta.put("parameterName", token.getParameterName());
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Devuelve la identidad de la sesión actual. El frontend la usa al
     * cargar el dashboard para validar la sesión y pintar los datos.
     */
    @GetMapping("/sesion")
    public ResponseEntity<?> sesion() {

        UsuarioSesion usuario = sesionActual.usuario();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("usuario", respuestaSesion(usuario));
        respuesta.put("resumen",
                inventarioServicio.obtenerResumen(usuario.idEmpresa()));
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Cierra la sesión en el servidor y elimina las cookies de sesión y
     * CSRF. No basta con borrar datos del localStorage.
     */
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request,
                                    HttpServletResponse response) {

        // Libera la sesión única antes de invalidarla en el servidor.
        sesionUnica.liberar(request.getSession(false));
        sesionServicio.cerrar(request);

        response.addHeader(HttpHeaders.SET_COOKIE, cookieVacia(
                nombreCookieSesion, true).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, cookieVacia(
                "XSRF-TOKEN", false).toString());

        return ResponseEntity.ok(
                Map.of("success", true, "message", "Sesión cerrada correctamente")
        );
    }

    /**
     * Fecha de fin de suscripción de la empresa efectiva. El id de la ruta
     * se conserva por compatibilidad, pero nunca se usa para decidir de qué
     * empresa se devuelven los datos.
     */
    @GetMapping("/suscripcion/{idUsuario}")
    public ResponseEntity<?> obtenerSuscripcion(@PathVariable Integer idUsuario) {

        UsuarioSesion sesion = sesionActual.usuario();
        Integer idEmpresa = sesionActual.empresaPermitida(idUsuario);

        Optional<Usuario> empresaOpt =
                repositorioUsuario.findConRelaciones(idEmpresa);

        if (empresaOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("success", false, "message", "Usuario no encontrado")
            );
        }

        Usuario datos = empresaOpt.get();
        // Si el id corresponde a un empleado, la suscripción efectiva es la
        // de su empresa.
        Usuario empresa = datos.getEmpresa() != null ? datos.getEmpresa() : datos;

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("idEmpresa", empresa.getIdUsuario());
        respuesta.put("fechaExpiracion", empresa.getFechaFinSuscripcion() != null
                ? empresa.getFechaFinSuscripcion().toString()
                : null);
        respuesta.put("suscripcionHeredada", datos.getEmpresa() != null);
        respuesta.put("suscripcionVigente",
                sesion.esAdministrador() || estaVigente(empresa.getFechaFinSuscripcion()));
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Edita el nombre y el correo del usuario autenticado. El id que pueda
     * venir en el cuerpo se ignora.
     */
    @PutMapping("/perfil")
    public ResponseEntity<?> actualizarPerfil(@RequestBody PerfilRequest solicitud) {
        try {
            Map<String, Object> perfil = perfilServicio.actualizarPerfil(
                    sesionActual.idUsuario(), solicitud);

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
     * Cambia la contraseña del usuario autenticado. El id que pueda venir
     * en el cuerpo se ignora.
     */
    @PutMapping("/contrasena")
    public ResponseEntity<?> cambiarContrasena(
            @RequestBody CambioContrasenaRequest solicitud) {
        try {
            perfilServicio.cambiarContrasena(sesionActual.idUsuario(), solicitud);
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

    private Map<String, Object> respuestaSesion(UsuarioSesion usuario) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("idUsuario", usuario.idUsuario());
        datos.put("idEmpresa", usuario.idEmpresa());
        datos.put("nombre", usuario.nombre() != null ? usuario.nombre() : "");
        datos.put("nombreEmpresa", usuario.nombreEmpresa() != null
                ? usuario.nombreEmpresa() : "");
        datos.put("nit", usuario.nit() != null ? usuario.nit() : "");
        datos.put("empresaPrefijo", usuario.getEmpresaPrefijo());
        datos.put("email", usuario.correo());
        datos.put("rol", usuario.rol());
        datos.put("suscripcionHeredada", usuario.suscripcionHeredada());
        datos.put("suscripcionVigente", usuario.tieneSuscripcionVigente());
        datos.put("fechaExpiracion", usuario.fechaExpiracion() != null
                ? usuario.fechaExpiracion().toString()
                : null);
        return datos;
    }

    private ResponseCookie cookieVacia(String nombre, boolean httpOnly) {
        return ResponseCookie.from(nombre, "")
                .path("/")
                .maxAge(0)
                .httpOnly(httpOnly)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .build();
    }

    private boolean estaVigente(OffsetDateTime fecha) {
        return fecha != null && fecha.isAfter(OffsetDateTime.now());
    }
}
