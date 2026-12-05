package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.config.UsuarioSesion;

import java.net.URI;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Entrega las páginas HTML desde dentro del jar, nunca desde el disco del
 * servidor web.
 *
 * <p>Las páginas privadas solo llegan aquí después de que Spring Security
 * comprobó la sesión y el rol (ver {@code SecurityConfig}). Por eso ya no
 * existe una URL pública del tipo {@code /dashboard.html}: el navegador solo
 * ve rutas limpias y un archivo HTML directo responde 404 o redirige a su
 * ruta canónica.</p>
 */
@Controller
public class Controlador_Paginas {

    private static final MediaType HTML_UTF8 =
            MediaType.parseMediaType("text/html;charset=UTF-8");

    /**
     * Página informativa de inicio: qué hace InvenPlay, cómo funciona y
     * para quién es. Es pública y no depende de la sesión.
     */
    @GetMapping("/")
    public ResponseEntity<Resource> inicio() {
        return pagina("Index.html");
    }

    /** Inicio de sesión. Si ya hay una sesión válida, va a su panel. */
    @GetMapping("/inicio")
    public ResponseEntity<?> inicioSesion(Authentication autenticacion) {

        if (autenticacion != null
                && autenticacion.getPrincipal() instanceof UsuarioSesion usuario) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(panelDe(usuario)))
                    .build();
        }

        return pagina("Inicio.html");
    }

    // ------------------------------------------------------------------
    // Paneles privados (protegidos por SecurityConfig)
    // ------------------------------------------------------------------

    @GetMapping("/dashboard")
    public ResponseEntity<Resource> dashboard() {
        return pagina("Dashboar-inicio.html");
    }

    @GetMapping("/empresa")
    public ResponseEntity<Resource> empresa() {
        return pagina("Dashboar-empresa.html");
    }

    @GetMapping("/administracion")
    public ResponseEntity<Resource> administracion() {
        return pagina("Dashboard-admin.html");
    }

    // ------------------------------------------------------------------
    // Páginas públicas
    // ------------------------------------------------------------------

    @GetMapping("/contacto")
    public ResponseEntity<Resource> contacto() {
        return pagina("Contacto.html");
    }

    @GetMapping("/terminos")
    public ResponseEntity<Resource> terminos() {
        return pagina("Terminos.html");
    }

    @GetMapping("/privacidad")
    public ResponseEntity<Resource> privacidad() {
        return pagina("Privacidad.html");
    }

    @GetMapping("/cookies")
    public ResponseEntity<Resource> cookies() {
        return pagina("Cookies.html");
    }

    /** Registro público de cuentas de empresa. */
    @GetMapping("/registro")
    public ResponseEntity<Resource> registro() {
        return pagina("Registro.html");
    }

    /** Recuperación de contraseña con código por correo. */
    @GetMapping("/recuperar")
    public ResponseEntity<Resource> recuperar() {
        return pagina("Recuperar.html");
    }

    // ------------------------------------------------------------------
    // Compatibilidad con los nombres .html antiguos
    // ------------------------------------------------------------------

    @GetMapping({"/index.html", "/Index.html"})
    public ResponseEntity<Void> indexAntiguo() {
        return redirigir("/");
    }

    @GetMapping({"/Inicio.html", "/inicio.html"})
    public ResponseEntity<Void> inicioSesionAntiguo() {
        return redirigir("/inicio");
    }

    @GetMapping({"/Dashboar-inicio.html", "/dashboar-inicio.html"})
    public ResponseEntity<Void> dashboardAntiguo() {
        return redirigir("/dashboard");
    }

    @GetMapping({"/Dashboar-empresa.html", "/dashboar-empresa.html"})
    public ResponseEntity<Void> empresaAntiguo() {
        return redirigir("/empresa");
    }

    @GetMapping({"/Dashboard-admin.html", "/dashboard-admin.html"})
    public ResponseEntity<Void> administracionAntiguo() {
        return redirigir("/administracion");
    }

    @GetMapping({"/Contacto.html", "/contacto.html"})
    public ResponseEntity<Void> contactoAntiguo() {
        return redirigir("/contacto");
    }

    @GetMapping({"/Terminos.html", "/terminos.html"})
    public ResponseEntity<Void> terminosAntiguo() {
        return redirigir("/terminos");
    }

    @GetMapping({"/Privacidad.html", "/privacidad.html"})
    public ResponseEntity<Void> privacidadAntiguo() {
        return redirigir("/privacidad");
    }

    @GetMapping({"/Cookies.html", "/cookies.html"})
    public ResponseEntity<Void> cookiesAntiguo() {
        return redirigir("/cookies");
    }

    @GetMapping({"/Registro.html", "/registro.html"})
    public ResponseEntity<Void> registroAntiguo() {
        return redirigir("/registro");
    }

    @GetMapping({"/Recuperar.html", "/recuperar.html"})
    public ResponseEntity<Void> recuperarAntiguo() {
        return redirigir("/recuperar");
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    /**
     * Lee la página del classpath privado {@code paginas/}. No se acepta
     * ningún nombre que venga de la petición: solo las constantes de esta
     * clase, así que no hay forma de recorrer directorios.
     */
    private ResponseEntity<Resource> pagina(String archivo) {

        Resource recurso = new ClassPathResource("paginas/" + archivo);

        if (!recurso.exists()) {
            return ResponseEntity.<Resource>status(HttpStatus.NOT_FOUND).build();
        }

        return ResponseEntity.ok()
                .contentType(HTML_UTF8)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Frame-Options", "DENY")
                .header("Referrer-Policy", "strict-origin-when-cross-origin")
                .body(recurso);
    }

    private ResponseEntity<Void> redirigir(String destino) {
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                .location(URI.create(destino))
                .build();
    }

    private String panelDe(UsuarioSesion usuario) {
        if (UsuarioSesion.ROL_EMPRESA.equalsIgnoreCase(usuario.rol())) {
            return "/empresa";
        }
        if (UsuarioSesion.ROL_ADMINISTRADOR.equalsIgnoreCase(usuario.rol())) {
            return "/administracion";
        }
        return "/dashboard";
    }
}
