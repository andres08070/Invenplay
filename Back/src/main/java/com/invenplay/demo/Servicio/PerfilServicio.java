package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CambioContrasenaRequest;
import com.invenplay.demo.BD.PerfilRequest;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Actualiza los datos editables del usuario desde el modal de
 * configuración del dashboard (nombre de la empresa, correo y
 * contraseña).
 */
@Service
public class PerfilServicio {

    private static final Pattern CORREO_VALIDO =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static final int LONGITUD_MINIMA_CONTRASENA = 6;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ContrasenaServicio contrasenaServicio;

    @Transactional
    public Map<String, Object> actualizarPerfil(Integer idUsuario,
                                                PerfilRequest solicitud) {

        if (solicitud == null || idUsuario == null) {
            throw new IllegalArgumentException("No se identificó el usuario a actualizar");
        }

        String nombre = solicitud.getNombreEmpresa() == null
                ? "" : solicitud.getNombreEmpresa().trim();
        String correo = solicitud.getCorreo() == null
                ? "" : solicitud.getCorreo().trim().toLowerCase();

        if (nombre.isEmpty()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }
        if (nombre.length() > 120) {
            throw new IllegalArgumentException("El nombre no puede superar 120 caracteres");
        }
        if (correo.isEmpty()) {
            throw new IllegalArgumentException("El correo no puede estar vacío");
        }
        if (correo.length() > 120 || !CORREO_VALIDO.matcher(correo).matches()) {
            throw new IllegalArgumentException("Ingresa un correo electrónico válido");
        }

        Usuario usuario = obtenerUsuario(idUsuario);

        Optional<Usuario> existente = repositorioUsuario.findByCorreo(correo);
        if (existente.isPresent()
                && !existente.get().getIdUsuario().equals(usuario.getIdUsuario())) {
            throw new IllegalArgumentException("Ese correo ya está registrado en otra cuenta");
        }

        usuario.setNombreEmpresa(nombre);
        usuario.setCorreo(correo);

        registrarUsuarioAuditoria(usuario.getIdUsuario());
        repositorioUsuario.saveAndFlush(usuario);

        Map<String, Object> perfil = new LinkedHashMap<>();
        perfil.put("idUsuario", usuario.getIdUsuario());
        perfil.put("nombre", usuario.getNombreEmpresa());
        perfil.put("email", usuario.getCorreo());
        return perfil;
    }

    @Transactional
    public void cambiarContrasena(Integer idUsuario,
                                  CambioContrasenaRequest solicitud) {

        if (solicitud == null || idUsuario == null) {
            throw new IllegalArgumentException("No se identificó el usuario a actualizar");
        }

        String actual = solicitud.getContrasenaActual() == null
                ? "" : solicitud.getContrasenaActual().trim();
        String nueva = solicitud.getContrasenaNueva() == null
                ? "" : solicitud.getContrasenaNueva().trim();

        if (actual.isEmpty() || nueva.isEmpty()) {
            throw new IllegalArgumentException("Debes completar la contraseña actual y la nueva");
        }
        if (nueva.length() < LONGITUD_MINIMA_CONTRASENA) {
            throw new IllegalArgumentException(
                    "La nueva contraseña debe tener al menos "
                    + LONGITUD_MINIMA_CONTRASENA + " caracteres");
        }
        if (nueva.equals(actual)) {
            throw new IllegalArgumentException(
                    "La nueva contraseña debe ser diferente a la actual");
        }

        Usuario usuario = obtenerUsuario(idUsuario);

        if (!contrasenaServicio.coincide(actual, usuario.getContrasena())) {
            throw new IllegalArgumentException("La contraseña actual no es correcta");
        }

        usuario.setContrasena(contrasenaServicio.hashear(nueva));
        registrarUsuarioAuditoria(usuario.getIdUsuario());
        repositorioUsuario.saveAndFlush(usuario);
    }

    private Usuario obtenerUsuario(Integer idUsuario) {
        return repositorioUsuario.findByIdUsuario(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El usuario no existe"));
    }

    /**
     * El trigger de auditoría toma el usuario desde esta variable de
     * sesión para registrar el cambio.
     */
    private void registrarUsuarioAuditoria(Integer idUsuario) {
        entityManager.createNativeQuery(
                        "SELECT set_config('app.id_usuario_actual', :id, true)")
                .setParameter("id", String.valueOf(idUsuario))
                .getSingleResult();
    }
}
