package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.Rol;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.UsuarioAdminDto;
import com.invenplay.demo.BD.UsuarioAdminRequest;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioRol;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;

/**
 * Lógica del panel de administración: consulta de usuarios, cambios de
 * rol/estado y ajuste manual de la suscripción.
 */
@Service
public class AdminServicio {

    private static final int DIAS_SUSCRIPCION_POR_DEFECTO = 30;
    private static final int MAX_DIAS_AJUSTE = 3650;
    private static final Pattern CORREO_VALIDO =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private RepositorioRol repositorioRol;

    @Autowired
    private RepositorioEstado repositorioEstado;

    @Autowired
    private ContrasenaServicio contrasenaServicio;

    @Transactional(readOnly = true)
    public List<UsuarioAdminDto> listarUsuarios() {
        return repositorioUsuario.findAll().stream()
                .sorted(Comparator.comparing(Usuario::getIdUsuario))
                .map(UsuarioAdminDto::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> listarRoles() {
        return repositorioRol.findAll().stream()
                .map(Rol::getNombre)
                .sorted()
                .toList();
    }

    /**
     * Solo se ofrecen los estados que tienen sentido para un usuario.
     * "Agotado" y "Descontinuado" pertenecen al inventario.
     */
    @Transactional(readOnly = true)
    public List<String> listarEstadosUsuario() {
        return repositorioEstado.findAll().stream()
                .map(Estado::getNombre)
                .filter(nombre -> nombre.equalsIgnoreCase("Activo")
                        || nombre.equalsIgnoreCase("Inactivo"))
                .sorted()
                .toList();
    }

    @Transactional
    public UsuarioAdminDto crearUsuario(UsuarioAdminRequest solicitud) {
        if (solicitud == null) {
            throw new IllegalArgumentException("No se recibieron los datos del usuario");
        }

        String nombre = exigirTexto(solicitud.getNombreEmpresa(), "El nombre es obligatorio");
        String correo = exigirTexto(solicitud.getCorreo(), "El correo es obligatorio");
        String contrasena = exigirTexto(solicitud.getContrasena(), "La contraseña es obligatoria");

        if (nombre.length() > 120) {
            throw new IllegalArgumentException("El nombre no puede superar 120 caracteres");
        }
        validarCorreo(correo);
        validarContrasena(contrasena);

        validarCorreoDisponible(correo, null);

        String nombreRol = solicitud.getRol() != null && !solicitud.getRol().isBlank()
                ? solicitud.getRol().trim()
                : "Empresa";
        String nombreEstado = solicitud.getEstado() != null && !solicitud.getEstado().isBlank()
                ? solicitud.getEstado().trim()
                : "Activo";

        Rol rol = obtenerRol(nombreRol);

        Usuario usuario = new Usuario();
        usuario.setNombreEmpresa(nombre);
        usuario.setCorreo(correo);
        usuario.setContrasena(contrasenaServicio.hashear(contrasena));
        usuario.setTelefono(textoOpcional(solicitud.getTelefono()));
        usuario.setDireccion(textoOpcional(solicitud.getDireccion()));
        usuario.setRol(rol);
        usuario.setEstado(obtenerEstadoUsuario(nombreEstado));

        if (esRolEmpleado(rol)) {
            // El empleado no tiene NIT ni suscripción propios: ambos se
            // heredan de la empresa a la que queda asociado.
            usuario.setNit(null);
            usuario.setEmpresa(obtenerEmpresaEmpleado(solicitud.getIdEmpresa(), null));
            usuario.setFechaFinSuscripcion(null);
        } else {
            String nit = exigirTexto(solicitud.getNit(), "El NIT es obligatorio");
            if (nit.length() > 20) {
                throw new IllegalArgumentException("El NIT no puede superar 20 caracteres");
            }
            validarNitDisponible(nit, null);
            usuario.setNit(nit);
            usuario.setEmpresa(null);

            int dias = solicitud.getDiasSuscripcion() != null
                    ? solicitud.getDiasSuscripcion()
                    : DIAS_SUSCRIPCION_POR_DEFECTO;
            validarDiasSuscripcion(dias);

            usuario.setFechaFinSuscripcion(
                    esRolAdministrador(rol)
                            ? OffsetDateTime.now().plusYears(100)
                            : OffsetDateTime.now().plusDays(dias)
            );
        }

        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    @Transactional
    public UsuarioAdminDto actualizarUsuario(Integer idUsuario, UsuarioAdminRequest solicitud) {
        if (solicitud == null) {
            throw new IllegalArgumentException("No se recibieron los datos del usuario");
        }

        Usuario usuario = obtenerUsuario(idUsuario);

        if (solicitud.getNombreEmpresa() != null) {
            String nombre = exigirTexto(solicitud.getNombreEmpresa(), "El nombre no puede estar vacío");
            if (nombre.length() > 120) {
                throw new IllegalArgumentException("El nombre no puede superar 120 caracteres");
            }
            usuario.setNombreEmpresa(nombre);
        }

        if (solicitud.getCorreo() != null) {
            String correo = exigirTexto(solicitud.getCorreo(), "El correo no puede estar vacío");
            validarCorreo(correo);
            validarCorreoDisponible(correo, idUsuario);
            usuario.setCorreo(correo);
        }

        if (solicitud.getContrasena() != null && !solicitud.getContrasena().isBlank()) {
            String contrasena = solicitud.getContrasena().trim();
            validarContrasena(contrasena);
            usuario.setContrasena(contrasenaServicio.hashear(contrasena));
        }

        if (solicitud.getTelefono() != null) {
            usuario.setTelefono(textoOpcional(solicitud.getTelefono()));
        }

        if (solicitud.getDireccion() != null) {
            usuario.setDireccion(textoOpcional(solicitud.getDireccion()));
        }

        Rol rol = usuario.getRol();
        if (solicitud.getRol() != null && !solicitud.getRol().isBlank()) {
            rol = obtenerRol(solicitud.getRol().trim());
        }
        usuario.setRol(rol);

        if (solicitud.getEstado() != null && !solicitud.getEstado().isBlank()) {
            usuario.setEstado(obtenerEstadoUsuario(solicitud.getEstado().trim()));
        }

        if (esRolEmpleado(rol)) {
            Integer idEmpresa = solicitud.getIdEmpresa() != null
                    ? solicitud.getIdEmpresa()
                    : (usuario.getEmpresa() != null
                            ? usuario.getEmpresa().getIdUsuario()
                            : null);

            usuario.setEmpresa(obtenerEmpresaEmpleado(idEmpresa, idUsuario));
            usuario.setNit(null);
            usuario.setFechaFinSuscripcion(null);
        } else {
            usuario.setEmpresa(null);

            if (solicitud.getNit() != null) {
                String nit = exigirTexto(solicitud.getNit(), "El NIT no puede estar vacío");
                if (nit.length() > 20) {
                    throw new IllegalArgumentException("El NIT no puede superar 20 caracteres");
                }
                validarNitDisponible(nit, idUsuario);
                usuario.setNit(nit);
            }

            if (usuario.getNit() == null) {
                throw new IllegalArgumentException(
                        "El NIT es obligatorio para una cuenta de empresa o administrador");
            }
        }

        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    @Transactional
    public UsuarioAdminDto cambiarRol(Integer idUsuario, String rol) {
        Usuario usuario = obtenerUsuario(idUsuario);
        Rol nuevoRol = obtenerRol(exigirTexto(rol, "El rol es obligatorio"));

        if (esRolEmpleado(nuevoRol)) {
            if (usuario.getEmpresa() == null) {
                throw new IllegalArgumentException(
                        "Asigna la empresa del empleado desde la edición del usuario");
            }
            usuario.setNit(null);
        } else {
            if (usuario.getNit() == null) {
                throw new IllegalArgumentException(
                        "La cuenta necesita un NIT. Edita el usuario para asignarlo");
            }
            usuario.setEmpresa(null);
        }

        usuario.setRol(nuevoRol);
        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    @Transactional
    public UsuarioAdminDto cambiarEstado(Integer idUsuario, String estado) {
        Usuario usuario = obtenerUsuario(idUsuario);
        usuario.setEstado(obtenerEstadoUsuario(exigirTexto(estado, "El estado es obligatorio")));
        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    /**
     * Suma o resta días a la fecha de fin de suscripción. Si el usuario no
     * tiene fecha o ya está vencido y se suman días, se parte de hoy para
     * que la renovación sea efectiva desde el momento del pago.
     */
    @Transactional
    public UsuarioAdminDto ajustarSuscripcion(Integer idUsuario, Integer dias) {
        if (dias == null || dias == 0) {
            throw new IllegalArgumentException("Indica cuántos días sumar o restar");
        }
        if (Math.abs((long) dias) > MAX_DIAS_AJUSTE) {
            throw new IllegalArgumentException("El ajuste no puede superar "
                    + MAX_DIAS_AJUSTE + " días");
        }

        Usuario usuario = obtenerUsuario(idUsuario);

        if (usuario.getEmpresa() != null) {
            throw new IllegalArgumentException(
                    "La suscripción del empleado se gestiona desde su empresa");
        }

        OffsetDateTime ahora = OffsetDateTime.now();
        OffsetDateTime base = usuario.getFechaFinSuscripcion();

        if (base == null) {
            base = ahora;
        }

        if (dias > 0 && base.isBefore(ahora)) {
            base = ahora;
        }

        usuario.setFechaFinSuscripcion(base.plusDays(dias));
        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    @Transactional
    public void eliminarUsuario(Integer idUsuario) {
        Usuario usuario = obtenerUsuario(idUsuario);

        if (repositorioUsuario.countByEmpresa_IdUsuario(idUsuario) > 0) {
            throw new IllegalArgumentException(
                    "La empresa tiene empleados asociados. Reasígnalos o elimínalos antes de borrarla");
        }

        repositorioUsuario.delete(usuario);
    }

    private Usuario obtenerUsuario(Integer idUsuario) {
        if (idUsuario == null) {
            throw new IllegalArgumentException("El usuario es obligatorio");
        }

        return repositorioUsuario.findByIdUsuario(idUsuario)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado"));
    }

    private Rol obtenerRol(String nombre) {
        return repositorioRol.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new IllegalArgumentException("El rol indicado no existe"));
    }

    private boolean esRolEmpleado(Rol rol) {
        return rol != null && "Empleado".equalsIgnoreCase(rol.getNombre());
    }

    private boolean esRolAdministrador(Rol rol) {
        return rol != null && "Administrador".equalsIgnoreCase(rol.getNombre());
    }

    /**
     * Valida y devuelve la empresa a la que se asociará un empleado. Solo se
     * permiten cuentas con rol Empresa para evitar cadenas de empleados.
     */
    private Usuario obtenerEmpresaEmpleado(Integer idEmpresa, Integer idUsuarioActual) {
        if (idEmpresa == null) {
            throw new IllegalArgumentException(
                    "Selecciona la empresa a la que pertenece el empleado");
        }
        if (idUsuarioActual != null && idEmpresa.equals(idUsuarioActual)) {
            throw new IllegalArgumentException("Un usuario no puede ser su propia empresa");
        }

        Usuario empresa = repositorioUsuario.findByIdUsuario(idEmpresa)
                .orElseThrow(() -> new IllegalArgumentException(
                        "La empresa seleccionada no existe"));

        if (empresa.getRol() == null
                || !"Empresa".equalsIgnoreCase(empresa.getRol().getNombre())) {
            throw new IllegalArgumentException(
                    "Solo se puede asociar el empleado a una cuenta con rol Empresa");
        }
        if (empresa.getEmpresa() != null) {
            throw new IllegalArgumentException(
                    "La cuenta seleccionada ya pertenece a otra empresa");
        }

        return empresa;
    }

    private void validarDiasSuscripcion(int dias) {
        if (dias < 0 || dias > MAX_DIAS_AJUSTE) {
            throw new IllegalArgumentException("Los días de suscripción deben estar entre 0 y "
                    + MAX_DIAS_AJUSTE);
        }
    }

    private Estado obtenerEstadoUsuario(String nombre) {
        if (!nombre.equalsIgnoreCase("Activo") && !nombre.equalsIgnoreCase("Inactivo")) {
            throw new IllegalArgumentException("El estado indicado no es válido para un usuario");
        }

        return repositorioEstado.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new IllegalArgumentException("El estado indicado no existe"));
    }

    private void validarNitDisponible(String nit, Integer idActual) {
        repositorioUsuario.findByNit(nit).ifPresent(otro -> {
            if (idActual == null || !otro.getIdUsuario().equals(idActual)) {
                throw new IllegalArgumentException("Ya existe un usuario con ese NIT");
            }
        });
    }

    private void validarCorreoDisponible(String correo, Integer idActual) {
        repositorioUsuario.findByCorreoIgnoreCase(correo).ifPresent(otro -> {
            if (idActual == null || !otro.getIdUsuario().equals(idActual)) {
                throw new IllegalArgumentException("Ya existe un usuario con ese correo");
            }
        });
    }

    private void validarCorreo(String correo) {
        if (!CORREO_VALIDO.matcher(correo).matches()) {
            throw new IllegalArgumentException("Ingresa un correo electrónico válido");
        }
    }

    private void validarContrasena(String contrasena) {
        if (contrasena.length() < 6) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 6 caracteres");
        }
    }

    private String exigirTexto(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.trim();
    }

    private String textoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
