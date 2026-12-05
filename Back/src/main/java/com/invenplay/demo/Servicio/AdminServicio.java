package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.EmpresaAdminDto;
import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.Rol;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.UsuarioAdminDto;
import com.invenplay.demo.BD.UsuarioAdminRequest;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioRol;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.SesionUnicaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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

    @Autowired
    private SesionUnicaServicio sesionUnica;

    @Autowired
    private RepositorioInventario repositorioInventario;

    @Autowired
    private ImagenProductoServicio imagenProductoServicio;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<UsuarioAdminDto> listarUsuarios() {
        return listarUsuarios(false);
    }

    /**
     * Usuarios del panel. Por defecto no muestra las cuentas inactivas: al
     * inactivar una cuenta desaparece de la lista, que es lo que espera el
     * administrador. Con {@code incluirInactivos} se ven para reactivarlas.
     */
    @Transactional(readOnly = true)
    public List<UsuarioAdminDto> listarUsuarios(boolean incluirInactivos) {
        return repositorioUsuario.findAll().stream()
                .filter(usuario -> incluirInactivos || !esInactivo(usuario))
                .sorted(Comparator.comparing(Usuario::getIdUsuario))
                .map(usuario -> {
                    UsuarioAdminDto dto = new UsuarioAdminDto(usuario);
                    dto.setSesionActiva(
                            sesionUnica.tieneSesionActiva(usuario.getIdUsuario()));
                    return dto;
                })
                .toList();
    }

    private static boolean esInactivo(Usuario usuario) {
        return usuario.getEstado() != null
                && "Inactivo".equalsIgnoreCase(usuario.getEstado().getNombre());
    }

    /**
     * Empresas a las que se puede asociar un empleado, con cuántos
     * empleados tiene cada una (los vendedores no cuentan aquí). Un
     * empleado pertenece a una sola empresa.
     */
    @Transactional(readOnly = true)
    public List<EmpresaAdminDto> listarEmpresas() {
        return repositorioUsuario.findAll().stream()
                .filter(usuario -> esRolEmpresa(usuario.getRol()))
                .sorted(Comparator.comparing(
                        usuario -> usuario.getNombreEmpresa() == null
                                ? ""
                                : usuario.getNombreEmpresa(),
                        String.CASE_INSENSITIVE_ORDER))
                .map(usuario -> new EmpresaAdminDto(
                        usuario.getIdUsuario(),
                        usuario.getNombreEmpresa(),
                        usuario.getNit(),
                        usuario.getEstado() != null
                                ? usuario.getEstado().getNombre()
                                : null,
                        repositorioUsuario
                                .countByEmpresa_IdUsuarioAndRol_NombreIgnoreCase(
                                        usuario.getIdUsuario(), "Empleado")))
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

        if (esRolAdministrador(rol)) {
            throw new IllegalArgumentException(
                    "No se pueden crear cuentas de administrador desde el panel");
        }

        Usuario usuario = new Usuario();
        usuario.setNombreEmpresa(nombre);
        usuario.setCorreo(correo);
        usuario.setContrasena(contrasenaServicio.hashear(contrasena));
        usuario.setTelefono(ValidacionDatos.telefono(solicitud.getTelefono()));
        usuario.setDireccion(textoOpcional(solicitud.getDireccion()));
        usuario.setRol(rol);
        usuario.setEstado(obtenerEstadoUsuario(nombreEstado));

        if (esRolEmpleado(rol) || esRolVendedor(rol)) {
            // Ni el empleado ni el vendedor tienen NIT o suscripción propios:
            // ambos se heredan de la empresa. El vendedor además depende de
            // un empleado concreto, dueño del inventario que puede vender.
            Usuario empresa = obtenerEmpresaEmpleado(solicitud.getIdEmpresa(), null);
            usuario.setEmpresa(empresa);
            usuario.setNit(null);
            usuario.setFechaFinSuscripcion(null);
            usuario.setEmpleado(esRolVendedor(rol)
                    ? obtenerEmpleadoDelVendedor(
                            solicitud.getIdEmpleado(), empresa, null)
                    : null);
        } else {
            usuario.setEmpresa(null);
            usuario.setEmpleado(null);
            String nit = exigirTexto(solicitud.getNit(), "El NIT es obligatorio");
            if (nit.length() > 20) {
                throw new IllegalArgumentException("El NIT no puede superar 20 caracteres");
            }
            validarNitDisponible(nit, null);
            usuario.setNit(ValidacionDatos.nit(nit));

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
    public UsuarioAdminDto actualizarUsuario(Integer idUsuario,
                                             UsuarioAdminRequest solicitud,
                                             Integer idAdminActual) {
        if (solicitud == null) {
            throw new IllegalArgumentException("No se recibieron los datos del usuario");
        }

        Usuario usuario = obtenerUsuario(idUsuario);

        exigirCuentaModificable(usuario);

        Rol rolAnterior = usuario.getRol();
        String estadoAnterior = usuario.getEstado() != null
                ? usuario.getEstado().getNombre()
                : null;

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
            usuario.setTelefono(ValidacionDatos.telefono(solicitud.getTelefono()));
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
            // Un cambio manual del administrador manda: si lo desactiva, la
            // sincronización de licencias no debe reactivarlo después.
            usuario.setBloqueadoPorLicencia(false);
        }

        String estadoNuevo = usuario.getEstado() != null
                ? usuario.getEstado().getNombre()
                : null;

        validarCambioAdministrador(usuario, rolAnterior, estadoAnterior,
                rol, estadoNuevo, idAdminActual);
        validarEmpresaConEmpleados(usuario, rolAnterior, rol);
        validarEmpleadoConVendedores(usuario, rolAnterior, rol);

        if (esRolEmpleado(rol) || esRolVendedor(rol)) {
            Integer idEmpresa = solicitud.getIdEmpresa() != null
                    ? solicitud.getIdEmpresa()
                    : (usuario.getEmpresa() != null
                            ? usuario.getEmpresa().getIdUsuario()
                            : null);

            Usuario empresa = obtenerEmpresaEmpleado(idEmpresa, idUsuario);
            usuario.setEmpresa(empresa);
            usuario.setNit(null);
            usuario.setFechaFinSuscripcion(null);

            if (esRolVendedor(rol)) {
                Integer idJefe = solicitud.getIdEmpleado() != null
                        ? solicitud.getIdEmpleado()
                        : (usuario.getEmpleado() != null
                                ? usuario.getEmpleado().getIdUsuario()
                                : null);

                usuario.setEmpleado(obtenerEmpleadoDelVendedor(
                        idJefe, empresa, idUsuario));
            } else {
                usuario.setEmpleado(null);
            }
        } else {
            usuario.setEmpresa(null);
            usuario.setEmpleado(null);

            if (solicitud.getNit() != null) {
                String nit = exigirTexto(solicitud.getNit(), "El NIT no puede estar vacío");
                if (nit.length() > 20) {
                    throw new IllegalArgumentException("El NIT no puede superar 20 caracteres");
                }
                validarNitDisponible(nit, idUsuario);
                usuario.setNit(ValidacionDatos.nit(nit));
            }

            if (usuario.getNit() == null) {
                throw new IllegalArgumentException(
                        "El NIT es obligatorio para una cuenta de empresa o administrador");
            }
        }

        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    @Transactional
    public UsuarioAdminDto cambiarRol(Integer idUsuario, String rol,
                                      Integer idAdminActual) {
        Usuario usuario = obtenerUsuario(idUsuario);
        exigirCuentaModificable(usuario);
        Rol rolAnterior = usuario.getRol();
        String estadoAnterior = usuario.getEstado() != null
                ? usuario.getEstado().getNombre()
                : null;
        Rol nuevoRol = obtenerRol(exigirTexto(rol, "El rol es obligatorio"));

        validarCambioAdministrador(usuario, rolAnterior, estadoAnterior,
                nuevoRol, estadoAnterior, idAdminActual);
        validarEmpresaConEmpleados(usuario, rolAnterior, nuevoRol);
        validarEmpleadoConVendedores(usuario, rolAnterior, nuevoRol);

        if (esRolEmpleado(nuevoRol) || esRolVendedor(nuevoRol)) {
            if (usuario.getEmpresa() == null) {
                throw new IllegalArgumentException(
                        "Asigna la empresa del local desde la edición del usuario");
            }
            usuario.setNit(null);

            if (esRolVendedor(nuevoRol)) {
                if (usuario.getEmpleado() == null) {
                    throw new IllegalArgumentException(
                            "Edita el usuario para asignar el local del que depende el vendedor");
                }
            } else {
                usuario.setEmpleado(null);
            }
        } else {
            if (usuario.getNit() == null) {
                throw new IllegalArgumentException(
                        "La cuenta necesita un NIT. Edita el usuario para asignarlo");
            }
            usuario.setEmpresa(null);
            usuario.setEmpleado(null);
        }

        usuario.setRol(nuevoRol);
        return new UsuarioAdminDto(repositorioUsuario.save(usuario));
    }

    @Transactional
    public UsuarioAdminDto cambiarEstado(Integer idUsuario, String estado,
                                         Integer idAdminActual) {
        Usuario usuario = obtenerUsuario(idUsuario);
        exigirCuentaModificable(usuario);
        Rol rolActual = usuario.getRol();
        String estadoAnterior = usuario.getEstado() != null
                ? usuario.getEstado().getNombre()
                : null;

        Estado nuevoEstado = obtenerEstadoUsuario(
                exigirTexto(estado, "El estado es obligatorio"));

        validarCambioAdministrador(usuario, rolActual, estadoAnterior,
                rolActual, nuevoEstado.getNombre(), idAdminActual);

        usuario.setEstado(nuevoEstado);
        usuario.setBloqueadoPorLicencia(false);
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

        exigirCuentaModificable(usuario);

        if (usuario.getEmpresa() != null) {
            throw new IllegalArgumentException(
                    "La suscripción del local se gestiona desde su empresa");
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

    /**
     * Inactiva una cuenta en lugar de borrarla.
     *
     * <p>No se elimina nada de la base: la cuenta deja de poder iniciar
     * sesión, sus sesiones abiertas se cierran y desaparece de la lista del
     * panel. Así se conservan ventas, inventario, caja y pagos, y se puede
     * reactivar con el cambio de estado.</p>
     */
    @Transactional
    public void inactivarUsuario(Integer idUsuario, Integer idAdminActual) {
        Usuario usuario = obtenerUsuario(idUsuario);

        if (esRolAdministrador(usuario.getRol())) {
            throw new IllegalArgumentException(
                    "La cuenta de administrador está protegida y no se puede inactivar");
        }

        if (usuario.getIdUsuario().equals(idAdminActual)) {
            throw new IllegalArgumentException("No puedes inactivar tu propia cuenta");
        }

        if (esAdministradorActivo(usuario)
                && contarAdministradoresActivos() <= 1) {
            throw new IllegalArgumentException(
                    "Debe quedar al menos un administrador activo");
        }

        usuario.setEstado(obtenerEstadoUsuario("Inactivo"));
        usuario.setBloqueadoPorLicencia(false);
        repositorioUsuario.save(usuario);

        // Cierra las sesiones abiertas: el acceso se corta en la siguiente
        // petición, sin esperar a que caduque.
        sesionUnica.cerrarSesionesDe(idUsuario);
    }

    /**
     * Elimina la cuenta de la base junto con todo lo que depende de ella.
     *
     * <p>Una empresa se lleva sus locales y sus vendedores; un local se lleva
     * sus vendedores. Las ventas se borran explícitamente antes de la cuenta
     * (para que una cuenta con historial no bloquee la operación) y el
     * inventario, la caja, los créditos, las devoluciones, las licencias y
     * los pagos caen en cascada. Es la vía de limpieza del administrador: no
     * se puede deshacer.</p>
     */
    @Transactional
    public void eliminarUsuarioDefinitivo(Integer idUsuario, Integer idAdminActual) {

        Usuario usuario = obtenerUsuario(idUsuario);

        if (esRolAdministrador(usuario.getRol())) {
            throw new IllegalArgumentException(
                    "La cuenta de administrador está protegida y no se puede eliminar");
        }

        if (usuario.getIdUsuario().equals(idAdminActual)) {
            throw new IllegalArgumentException("No puedes eliminar tu propia cuenta");
        }

        if (esRolEmpresa(usuario.getRol())) {
            eliminarEmpresaCompleta(usuario);
            return;
        }

        if (esRolEmpleado(usuario.getRol())) {
            eliminarVendedores(usuario.getIdUsuario());
            borrarCuenta(usuario);
            return;
        }

        borrarCuenta(usuario);
    }

    /** Borra los vendedores de un local (o de una empresa) antes que su dueño. */
    private void eliminarVendedores(Integer idEmpleado) {

        for (Usuario vendedor : repositorioUsuario.findVendedoresDeEmpleado(idEmpleado)) {
            borrarCuenta(vendedor);
        }
    }

    /** Empresa: primero vendedores, luego locales, al final la empresa. */
    private void eliminarEmpresaCompleta(Usuario empresa) {

        // Se borran todos los usuarios que dependen de la empresa, no solo
        // los que tienen rol Empleado: si quedara un vendedor suelto, la
        // clave foránea de usuarios.id_empresa impediría borrar la empresa.
        for (Usuario dependiente : repositorioUsuario.findEmpleadosDeEmpresa(
                empresa.getIdUsuario())) {

            if (dependiente.getIdUsuario().equals(empresa.getIdUsuario())) {
                continue;
            }

            if (esRolEmpleado(dependiente.getRol())) {
                eliminarVendedores(dependiente.getIdUsuario());
            }

            borrarCuenta(dependiente);
        }

        borrarCuenta(empresa);
    }

    private void borrarCuenta(Usuario usuario) {

        Integer id = usuario.getIdUsuario();

        sesionUnica.cerrarSesionesDe(id);

        // Las fotografías se borran del disco cuando la transacción confirma.
        imagenProductoServicio.eliminarVariasCuandoSeConfirme(
                repositorioInventario.findImagenesDeCuenta(id));

        eliminarDependencias(id);

        repositorioUsuario.delete(usuario);
        repositorioUsuario.flush();
    }

    /**
     * Borra explícitamente las filas que referencian la cuenta.
     *
     * <p>No se puede confiar en el borrado en cascada: las bases migradas con
     * los scripts 09 (caja y fiados) y 11 (cierre de caja) dejaron esas
     * claves foráneas en {@code ON DELETE RESTRICT}. Al eliminar primero las
     * filas hijas, la cuenta se puede borrar igual en cualquier versión del
     * esquema.</p>
     *
     * <p>El orden importa: primero lo que referencia ventas y usuarios,
     * después las ventas, el inventario y por último la cuenta.</p>
     */
    private void eliminarDependencias(Integer id) {

        ejecutar("DELETE FROM devoluciones WHERE id_usuario = :id "
                + "OR id_empleado = :id OR id_vendedor = :id", id);

        ejecutar("DELETE FROM fiados WHERE id_usuario = :id "
                + "OR id_empleado = :id OR id_vendedor = :id", id);

        ejecutar("DELETE FROM caja_movimientos WHERE id_usuario = :id "
                + "OR id_empleado = :id", id);

        ejecutar("DELETE FROM caja_sesiones WHERE id_usuario = :id "
                + "OR id_empleado = :id", id);

        ejecutar("DELETE FROM venta_detalle WHERE id_venta IN ("
                + "SELECT id_venta FROM ventas WHERE id_usuario = :id "
                + "OR id_empleado = :id OR id_vendedor = :id)", id);

        ejecutar("DELETE FROM ventas WHERE id_usuario = :id "
                + "OR id_empleado = :id OR id_vendedor = :id", id);

        ejecutar("DELETE FROM movimientos_inventario WHERE id_usuario = :id "
                + "OR id_empleado = :id", id);

        // Para un local, sus productos son los que tienen id_empleado = id.
        // Para una empresa, los que tienen id_usuario = id.
        ejecutar("DELETE FROM inventario WHERE id_usuario = :id "
                + "OR id_empleado = :id", id);

        // Licencias antes que pagos: licencias_local.id_pago apunta a ellos.
        ejecutar("DELETE FROM licencias_local WHERE id_empresa = :id", id);
        ejecutar("DELETE FROM pagos_suscripcion WHERE id_empresa = :id", id);

        ejecutar("DELETE FROM aceptaciones_legales WHERE id_usuario = :id", id);
        ejecutar("DELETE FROM recuperacion_contrasena WHERE id_usuario = :id", id);
    }

    private void ejecutar(String sql, Integer id) {
        entityManager.createNativeQuery(sql)
                .setParameter("id", id)
                .executeUpdate();
    }

    /**
     * Cierra la sesión activa de una cuenta (la marca expirada y el filtro
     * la invalida en la siguiente petición del usuario).
     */
    @Transactional(readOnly = true)
    public int cerrarSesion(Integer idUsuario, Integer idAdminActual) {
        Usuario usuario = obtenerUsuario(idUsuario);

        if (usuario.getIdUsuario().equals(idAdminActual)) {
            throw new IllegalArgumentException(
                    "No puedes cerrar tu propia sesión desde el panel");
        }

        return sesionUnica.cerrarSesionesDe(idUsuario);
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

    /**
     * Empleado y vendedor son cuentas de local: viven dentro de una empresa y
     * cuelgan de la misma columna {@code usuarios.id_empresa}. El vendedor
     * además depende de un empleado.
     */
    private boolean esRolEmpleado(Rol rol) {
        return rol != null && "Empleado".equalsIgnoreCase(rol.getNombre());
    }

    private boolean esRolVendedor(Rol rol) {
        return rol != null && "Vendedor".equalsIgnoreCase(rol.getNombre());
    }

    private boolean esRolAdministrador(Rol rol) {
        return rol != null && "Administrador".equalsIgnoreCase(rol.getNombre());
    }

    /**
     * La cuenta de administrador está protegida: no se edita desde el panel
     * para que nadie pueda cambiar sus datos por error.
     */
    private void exigirCuentaModificable(Usuario usuario) {
        if (esRolAdministrador(usuario.getRol())) {
            throw new IllegalArgumentException(
                    "La cuenta de administrador está protegida y no se puede modificar desde el panel");
        }
    }

    private boolean esRolEmpresa(Rol rol) {
        return rol != null && "Empresa".equalsIgnoreCase(rol.getNombre());
    }

    private boolean esAdministradorActivo(Usuario usuario) {
        return esRolAdministrador(usuario.getRol())
                && usuario.getEstado() != null
                && "Activo".equalsIgnoreCase(usuario.getEstado().getNombre());
    }

    private long contarAdministradoresActivos() {
        return repositorioUsuario
                .countByRol_NombreIgnoreCaseAndEstado_NombreIgnoreCase(
                        "Administrador", "Activo");
    }

    /**
     * Impide que un administrador se quite a sí mismo el rol o se
     * desactive, y que la operación deje el sistema sin administradores
     * activos.
     */
    private void validarCambioAdministrador(Usuario usuario,
                                            Rol rolAnterior,
                                            String estadoAnterior,
                                            Rol rolNuevo,
                                            String estadoNuevo,
                                            Integer idAdminActual) {

        boolean esMismoAdmin = usuario.getIdUsuario().equals(idAdminActual);

        if (esMismoAdmin && !esRolAdministrador(rolNuevo)) {
            throw new IllegalArgumentException(
                    "No puedes quitarte el rol de administrador");
        }
        if (esMismoAdmin && !"Activo".equalsIgnoreCase(estadoNuevo)) {
            throw new IllegalArgumentException(
                    "No puedes desactivar tu propia cuenta");
        }

        boolean eraAdminActivo = esRolAdministrador(rolAnterior)
                && "Activo".equalsIgnoreCase(estadoAnterior);
        boolean seraAdminActivo = esRolAdministrador(rolNuevo)
                && "Activo".equalsIgnoreCase(estadoNuevo);

        if (eraAdminActivo && !seraAdminActivo
                && contarAdministradoresActivos() <= 1) {
            throw new IllegalArgumentException(
                    "Debe quedar al menos un administrador activo");
        }
    }

    /**
     * Una cuenta con rol Empresa que tiene empleados no puede cambiar a
     * otro rol sin reasignar o eliminar antes a sus empleados.
     */
    private void validarEmpresaConEmpleados(Usuario usuario,
                                            Rol rolAnterior,
                                            Rol rolNuevo) {

        if (esRolEmpresa(rolAnterior)
                && !esRolEmpresa(rolNuevo)
                && repositorioUsuario.countByEmpresa_IdUsuario(
                        usuario.getIdUsuario()) > 0) {
            throw new IllegalArgumentException(
                    "La empresa tiene locales asociados. Reasígnalos o elimínalos antes de cambiar su rol");
        }
    }

    /**
     * Valida y devuelve la empresa a la que se asociará un empleado o un
     * vendedor. Solo se permiten cuentas con rol Empresa para evitar cadenas
     * de locales.
     */
    private Usuario obtenerEmpresaEmpleado(Integer idEmpresa, Integer idUsuarioActual) {
        if (idEmpresa == null) {
            throw new IllegalArgumentException(
                    "Selecciona la empresa a la que pertenece el local o vendedor");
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
                    "Solo se puede asociar el local o vendedor a una cuenta con rol Empresa");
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
        PoliticaContrasena.validar(contrasena);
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

    /**
     * Un empleado que tiene vendedores no puede cambiar de rol sin
     * reasignarlos o eliminarlos antes. La jerarquía es
     * Empresa -> Empleado -> Vendedor.
     */
    private void validarEmpleadoConVendedores(Usuario usuario,
                                              Rol rolAnterior,
                                              Rol rolNuevo) {

        if (esRolEmpleado(rolAnterior)
                && !esRolEmpleado(rolNuevo)
                && repositorioUsuario.countByEmpleado_IdUsuario(
                        usuario.getIdUsuario()) > 0) {
            throw new IllegalArgumentException(
                    "El local tiene vendedores asociados. Reasígnalos o elimínalos antes de cambiar su rol");
        }
    }

    /**
     * Valida y devuelve el empleado del que dependerá un vendedor. Debe ser
     * un empleado de la misma empresa.
     */
    private Usuario obtenerEmpleadoDelVendedor(Integer idEmpleado,
                                               Usuario empresa,
                                               Integer idUsuarioActual) {

        if (idEmpleado == null) {
            throw new IllegalArgumentException(
                    "Selecciona el local del que depende el vendedor");
        }
        if (idUsuarioActual != null && idEmpleado.equals(idUsuarioActual)) {
            throw new IllegalArgumentException(
                    "Un vendedor no puede depender de sí mismo");
        }

        Usuario empleado = repositorioUsuario.findByIdUsuario(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local seleccionado no existe"));

        if (empleado.getRol() == null
                || !"Empleado".equalsIgnoreCase(empleado.getRol().getNombre())) {
            throw new IllegalArgumentException(
                    "Solo se puede asociar un vendedor a una cuenta con rol Local");
        }

        if (empleado.getEmpresa() == null
                || !empleado.getEmpresa().getIdUsuario()
                        .equals(empresa.getIdUsuario())) {
            throw new IllegalArgumentException(
                    "El local seleccionado no pertenece a la empresa indicada");
        }

        return empleado;
    }
}
