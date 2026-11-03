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
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro público de una empresa. Crea la cuenta con rol Empresa, un
 * periodo de prueba y deja la evidencia de la aceptación de los documentos
 * legales (fecha, versiones, IP y navegador).
 */
@Service
public class RegistroServicio {

    private static final Pattern CORREO_VALIDO =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int LONGITUD_MINIMA_CONTRASENA = 8;
    private static final int MAX_NOMBRE = 120;
    private static final int MAX_NIT = 20;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private RepositorioRol repositorioRol;

    @Autowired
    private RepositorioEstado repositorioEstado;

    @Autowired
    private RepositorioAceptacionLegal repositorioAceptacion;

    @Autowired
    private ContrasenaServicio contrasenaServicio;

    @Value("${app.registro.dias-prueba:15}")
    private int diasPrueba;

    @Value("${app.legal.version-terminos:2026-11-01}")
    private String versionTerminos;

    @Value("${app.legal.version-privacidad:2026-11-01}")
    private String versionPrivacidad;

    /**
     * Valida los datos, crea la empresa y registra la aceptación legal.
     * Devuelve la cuenta creada para poder iniciar sesión de inmediato.
     */
    @Transactional
    public Usuario registrar(RegistroRequest solicitud, String ip, String navegador) {

        if (solicitud == null) {
            throw new IllegalArgumentException("No se recibieron los datos del registro");
        }

        String nombre = exigir(solicitud.getNombreEmpresa(),
                "El nombre de la empresa es obligatorio");
        if (nombre.length() > MAX_NOMBRE) {
            throw new IllegalArgumentException(
                    "El nombre no puede superar " + MAX_NOMBRE + " caracteres");
        }

        String nit = exigir(solicitud.getNit(), "El NIT es obligatorio");
        if (nit.length() > MAX_NIT) {
            throw new IllegalArgumentException(
                    "El NIT no puede superar " + MAX_NIT + " caracteres");
        }

        String correo = exigir(solicitud.getCorreo(), "El correo es obligatorio")
                .toLowerCase();
        if (correo.length() > 120 || !CORREO_VALIDO.matcher(correo).matches()) {
            throw new IllegalArgumentException("Ingresa un correo electrónico válido");
        }

        String contrasena = solicitud.getContrasena() == null
                ? ""
                : solicitud.getContrasena();

        if (contrasena.length() < LONGITUD_MINIMA_CONTRASENA) {
            throw new IllegalArgumentException(
                    "La contraseña debe tener al menos "
                    + LONGITUD_MINIMA_CONTRASENA + " caracteres");
        }

        if (!Boolean.TRUE.equals(solicitud.getAceptaTerminos())
                || !Boolean.TRUE.equals(solicitud.getAceptaPrivacidad())) {
            throw new IllegalArgumentException(
                    "Debes aceptar los Términos y la Política de Tratamiento de Datos");
        }

        if (repositorioUsuario.findByCorreoIgnoreCase(correo).isPresent()) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese correo");
        }
        if (repositorioUsuario.findByNit(nit).isPresent()) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese NIT");
        }

        Rol rol = repositorioRol.findByNombreIgnoreCase("Empresa")
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el rol Empresa en la base de datos"));

        Estado estado = repositorioEstado.findByNombreIgnoreCase("Activo")
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el estado Activo en la base de datos"));

        Usuario usuario = new Usuario();
        usuario.setNombreEmpresa(nombre);
        usuario.setNit(nit);
        usuario.setCorreo(correo);
        usuario.setContrasena(contrasenaServicio.hashear(contrasena));
        usuario.setTelefono(textoOpcional(solicitud.getTelefono()));
        usuario.setDireccion(textoOpcional(solicitud.getDireccion()));
        usuario.setRol(rol);
        usuario.setEstado(estado);
        usuario.setEmpresa(null);
        usuario.setFechaFinSuscripcion(
                OffsetDateTime.now().plusDays(Math.max(diasPrueba, 0)));

        Usuario guardado = repositorioUsuario.saveAndFlush(usuario);

        AceptacionLegal aceptacion = new AceptacionLegal();
        aceptacion.setUsuario(guardado);
        aceptacion.setCorreo(correo);
        aceptacion.setVersionTerminos(versionTerminos);
        aceptacion.setVersionPrivacidad(versionPrivacidad);
        aceptacion.setFecha(OffsetDateTime.now());
        aceptacion.setIp(recortar(ip, 45));
        aceptacion.setUserAgent(recortar(navegador, 255));
        repositorioAceptacion.save(aceptacion);

        return guardado;
    }

    private String exigir(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.trim();
    }

    private String textoOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private String recortar(String valor, int maximo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo);
    }
}
