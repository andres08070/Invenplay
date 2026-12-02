package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.AceptacionLegal;
import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.RegistroRequest;
import com.invenplay.demo.BD.Rol;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioAceptacionLegal;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioRol;
import com.invenplay.demo.Repositorio.RepositorioUsuario;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro público de cuentas de empresa.
 *
 * <p>Crea la cuenta con rol {@code Empresa}, estado {@code Activo} y, si está
 * configurado, unos días de prueba. Guarda también la aceptación de los
 * documentos legales con la versión vigente y la IP.</p>
 *
 * <p>Todos los controles se repiten en el servidor: el formulario del
 * navegador solo mejora la experiencia.</p>
 */
@Service
public class RegistroServicio {

    private static final Logger registro = LoggerFactory.getLogger(RegistroServicio.class);

    private static final Pattern CORREO =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern TELEFONO =
            Pattern.compile("^[0-9+()\\-\\s]{7,20}$");

    private static final Pattern NIT =
            Pattern.compile("^[0-9\\-]{5,20}$");

    private static final int CLAVE_MINIMA = 8;
    private static final int CLAVE_MAXIMA = 72;

    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioRol repositorioRol;
    private final RepositorioEstado repositorioEstado;
    private final RepositorioAceptacionLegal repositorioAceptacion;
    private final ContrasenaServicio contrasenaServicio;

    private final int diasPrueba;
    private final String versionTerminos;
    private final String versionPrivacidad;

    public RegistroServicio(
            RepositorioUsuario repositorioUsuario,
            RepositorioRol repositorioRol,
            RepositorioEstado repositorioEstado,
            RepositorioAceptacionLegal repositorioAceptacion,
            ContrasenaServicio contrasenaServicio,
            @Value("${app.registro.dias-prueba:7}") int diasPrueba,
            @Value("${app.legal.version-terminos:2026-11-01}") String versionTerminos,
            @Value("${app.legal.version-privacidad:2026-11-01}") String versionPrivacidad) {

        this.repositorioUsuario = repositorioUsuario;
        this.repositorioRol = repositorioRol;
        this.repositorioEstado = repositorioEstado;
        this.repositorioAceptacion = repositorioAceptacion;
        this.contrasenaServicio = contrasenaServicio;
        this.diasPrueba = Math.max(0, Math.min(diasPrueba, 365));
        this.versionTerminos = versionTerminos;
        this.versionPrivacidad = versionPrivacidad;
    }

    public int getDiasPrueba() {
        return diasPrueba;
    }

    @Transactional
    public Usuario registrar(RegistroRequest solicitud, String ip, String agente) {

        if (solicitud == null) {
            throw new IllegalArgumentException("Faltan los datos del registro");
        }

        String nombre = requerido(solicitud.nombreEmpresa(), "El nombre de la empresa");

        if (nombre.length() < 3) {
            throw new IllegalArgumentException(
                    "El nombre de la empresa debe tener al menos 3 caracteres");
        }

        if (nombre.length() > 120) {
            throw new IllegalArgumentException(
                    "El nombre de la empresa no puede superar 120 caracteres");
        }

        String correo = requerido(solicitud.correo(), "El correo")
                .toLowerCase(Locale.ROOT);

        if (correo.length() > 120 || !CORREO.matcher(correo).matches()) {
            throw new IllegalArgumentException("Escribe un correo válido");
        }

        String telefono = opcional(solicitud.telefono(), 20, "El teléfono");

        if (telefono != null && !TELEFONO.matcher(telefono).matches()) {
            throw new IllegalArgumentException(
                    "El teléfono solo admite números, espacios, +, - y paréntesis");
        }

        String nit = requerido(solicitud.nit(), "El NIT es obligatorio");

        if (nit.length() > 20 || !NIT.matcher(nit).matches()) {
            throw new IllegalArgumentException(
                    "El NIT solo admite números y guiones (5 a 20 caracteres)");
        }

        String clave = solicitud.contrasena();

        PoliticaContrasena.validar(clave);

        if (clave.trim().equalsIgnoreCase(correo)) {
            throw new IllegalArgumentException(
                    "La contraseña no puede ser igual al correo");
        }

        if (!solicitud.aceptaTerminos() || !solicitud.aceptaDatos()) {
            throw new IllegalArgumentException(
                    "Debes aceptar los términos y la política de tratamiento de datos");
        }

        if (repositorioUsuario.findByCorreoIgnoreCase(correo).isPresent()) {
            throw new IllegalArgumentException(
                    "Ya existe una cuenta con ese correo. Inicia sesión o usa otro.");
        }

        if (nit != null && repositorioUsuario.findByNit(nit).isPresent()) {
            throw new IllegalArgumentException(
                    "Ya existe una cuenta con ese NIT");
        }

        Rol rolEmpresa = repositorioRol.findByNombreIgnoreCase("Empresa")
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el rol Empresa"));

        Estado estadoActivo = repositorioEstado.findByNombreIgnoreCase("Activo")
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el estado Activo"));

        Usuario usuario = new Usuario();
        usuario.setNombreEmpresa(nombre);
        usuario.setCorreo(correo);
        usuario.setContrasena(contrasenaServicio.hashear(clave));
        usuario.setTelefono(telefono);
        usuario.setNit(nit);
        usuario.setRol(rolEmpresa);
        usuario.setEstado(estadoActivo);
        usuario.setFechaFinSuscripcion(diasPrueba > 0
                ? OffsetDateTime.now().plusDays(diasPrueba)
                : null);

        Usuario guardado = repositorioUsuario.save(usuario);

        AceptacionLegal aceptacion = new AceptacionLegal();
        aceptacion.setUsuario(guardado);
        aceptacion.setCorreo(correo);
        aceptacion.setVersionTerminos(versionTerminos);
        aceptacion.setVersionPrivacidad(versionPrivacidad);
        aceptacion.setIp(recortar(ip, 45));
        aceptacion.setUserAgent(recortar(agente, 255));

        repositorioAceptacion.save(aceptacion);

        registro.info("Cuenta de empresa registrada: {} ({} días de prueba)",
                correo, diasPrueba);

        return guardado;
    }

    /* ---------------------------------------------------------
       Utilidades de validación
       --------------------------------------------------------- */

    private static String requerido(String valor, String nombre) {

        String limpio = valor == null ? "" : valor.trim();

        if (limpio.isEmpty()) {
            throw new IllegalArgumentException(nombre + " es obligatorio");
        }

        return limpio;
    }

    private static String opcional(String valor, int maximo, String nombre) {

        String limpio = valor == null ? "" : valor.trim();

        if (limpio.isEmpty()) {
            return null;
        }

        if (limpio.length() > maximo) {
            throw new IllegalArgumentException(
                    nombre + " no puede superar " + maximo + " caracteres");
        }

        return limpio;
    }

    private static String recortar(String valor, int maximo) {

        if (valor == null || valor.isBlank()) {
            return null;
        }

        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }
}
