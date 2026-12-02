package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CrearCuentaEquipoRequest;
import com.invenplay.demo.BD.CuentaEquipoDto;
import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.EstadoEquipoDto;
import com.invenplay.demo.BD.Rol;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioLicenciaLocal;
import com.invenplay.demo.Repositorio.RepositorioRol;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.SesionUnicaServicio;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Locales y vendedores que administra la propia empresa.
 *
 * <p>La membresía incluye 1 local; cada cupo comprado habilita un local más.
 * Dentro de cada local la empresa puede crear los vendedores que quiera.</p>
 */
@Service
public class EmpresaEquipoServicio {

    private static final Logger registro = LoggerFactory.getLogger(EmpresaEquipoServicio.class);

    private static final Pattern CORREO =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final int CLAVE_MINIMA = 8;
    private static final int CLAVE_MAXIMA = 72;
    private static final int LOCALES_INCLUIDOS = 1;

    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioRol repositorioRol;
    private final RepositorioEstado repositorioEstado;
    private final RepositorioLicenciaLocal repositorioLicencia;
    private final ContrasenaServicio contrasenaServicio;
    private final SesionUnicaServicio sesionUnica;

    public EmpresaEquipoServicio(RepositorioUsuario repositorioUsuario,
                                 RepositorioRol repositorioRol,
                                 RepositorioEstado repositorioEstado,
                                 RepositorioLicenciaLocal repositorioLicencia,
                                 ContrasenaServicio contrasenaServicio,
                                 SesionUnicaServicio sesionUnica) {
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioRol = repositorioRol;
        this.repositorioEstado = repositorioEstado;
        this.repositorioLicencia = repositorioLicencia;
        this.contrasenaServicio = contrasenaServicio;
        this.sesionUnica = sesionUnica;
    }

    /* =========================================================
       Estado del equipo
       ========================================================= */

    @Transactional
    public EstadoEquipoDto estado(Integer idEmpresa) {

        Usuario empresa = obtenerEmpresa(idEmpresa);

        // Si una licencia venció, los locales que ya no cubre se inactivan.
        sincronizarLocales(idEmpresa);

        Optional<Usuario> local = primerLocal(idEmpresa);
        int usados = contarLocales(idEmpresa);
        int licenciados = licenciasVigentes(idEmpresa);
        int permitidos = LOCALES_INCLUIDOS + licenciados;

        boolean tieneLocal = local.isPresent();
        boolean tieneVendedor = local
                .map(empleado -> repositorioUsuario
                        .countByEmpleado_IdUsuario(empleado.getIdUsuario()) > 0)
                .orElse(false);

        return new EstadoEquipoDto(
                suscripcionVigente(empresa),
                diasRestantes(empresa),
                tieneLocal,
                local.map(Usuario::getIdUsuario).orElse(null),
                local.map(Usuario::getNombreEmpresa).orElse(null),
                tieneVendedor,
                !tieneLocal,
                usados,
                permitidos,
                suscripcionVigente(empresa) && usados < permitidos,
                licenciados);
    }

    /* =========================================================
       Locales
       ========================================================= */

    @Transactional
    public CuentaEquipoDto crearLocal(Integer idEmpresa,
                                      CrearCuentaEquipoRequest solicitud) {

        Usuario empresa = obtenerEmpresa(idEmpresa);

        exigirMembresia(empresa);

        sincronizarLocales(idEmpresa);

        int permitidos = LOCALES_INCLUIDOS + licenciasVigentes(idEmpresa);
        int usados = contarLocales(idEmpresa);

        if (usados >= permitidos) {
            throw new IllegalArgumentException(
                    "Ya usaste tus " + permitidos + " local(es). Compra un local "
                    + "adicional en la pestaña Locales para crear otro.");
        }

        Usuario local = construirCuenta(solicitud, "Empleado", "El local");

        local.setEmpresa(empresa);
        local.setNit(null);
        local.setFechaFinSuscripcion(null);

        Usuario guardado = repositorioUsuario.save(local);

        registro.info("La empresa {} creó el local {} ({}/{})",
                idEmpresa, guardado.getCorreo(), usados + 1, permitidos);

        return CuentaEquipoDto.de(guardado);
    }

    /* =========================================================
       Vendedores (ilimitados por local)
       ========================================================= */

    /** Vendedores activos de un local de la empresa. */
    @Transactional(readOnly = true)
    public List<CuentaEquipoDto> vendedores(Integer idEmpresa, Integer idLocal) {

        Usuario local = validarLocal(idEmpresa, idLocal);

        return repositorioUsuario.findVendedoresDeEmpleado(local.getIdUsuario())
                .stream()
                .filter(vendedor -> vendedor.getEstado() != null
                        && "Activo".equalsIgnoreCase(vendedor.getEstado().getNombre()))
                .map(CuentaEquipoDto::de)
                .toList();
    }

    /**
     * Quita un vendedor del local. No se borra la cuenta: se inactiva, deja de
     * aparecer en el local y pierde el acceso en su siguiente petición. Así no
     * se pierden sus ventas ni sus fiados.
     */
    @Transactional
    public void inactivarVendedor(Integer idEmpresa, Integer idLocal,
                                  Integer idVendedor) {

        Usuario empresa = obtenerEmpresa(idEmpresa);

        exigirMembresia(empresa);

        Usuario local = validarLocal(idEmpresa, idLocal);

        Usuario vendedor = repositorioUsuario.findConRelaciones(idVendedor)
                .orElseThrow(() -> new IllegalArgumentException("El vendedor no existe"));

        if (vendedor.getEmpleado() == null
                || !vendedor.getEmpleado().getIdUsuario().equals(local.getIdUsuario())) {
            throw new IllegalArgumentException(
                    "Ese vendedor no pertenece a este local");
        }

        if (vendedor.getRol() == null
                || !"Vendedor".equalsIgnoreCase(vendedor.getRol().getNombre())) {
            throw new IllegalArgumentException("Ese usuario no es un vendedor");
        }

        Estado inactivo = repositorioEstado.findByNombreIgnoreCase("Inactivo")
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el estado Inactivo"));

        vendedor.setEstado(inactivo);
        repositorioUsuario.save(vendedor);

        registro.info("La empresa {} quitó al vendedor {} del local {}",
                idEmpresa, idVendedor, idLocal);
    }

    @Transactional
    public CuentaEquipoDto crearVendedor(Integer idEmpresa, Integer idLocal,
                                         CrearCuentaEquipoRequest solicitud) {

        Usuario empresa = obtenerEmpresa(idEmpresa);

        exigirMembresia(empresa);

        Usuario local = validarLocal(idEmpresa, idLocal);

        Usuario vendedor = construirCuenta(solicitud, "Vendedor", "El vendedor");

        vendedor.setEmpresa(empresa);
        vendedor.setEmpleado(local);
        vendedor.setNit(null);
        vendedor.setFechaFinSuscripcion(null);

        Usuario guardado = repositorioUsuario.save(vendedor);

        registro.info("La empresa {} creó el vendedor {} en el local {}",
                idEmpresa, guardado.getCorreo(), idLocal);

        return CuentaEquipoDto.de(guardado);
    }

    /** Comprueba que el local exista, sea de la empresa y tenga rol Empleado. */
    private Usuario validarLocal(Integer idEmpresa, Integer idLocal) {

        Usuario local = repositorioUsuario.findConRelaciones(idLocal)
                .orElseThrow(() -> new IllegalArgumentException("El local no existe"));

        if (local.getEmpresa() == null
                || !local.getEmpresa().getIdUsuario().equals(idEmpresa)) {
            throw new IllegalArgumentException("Ese local no pertenece a tu empresa");
        }

        if (local.getRol() == null
                || !"Empleado".equalsIgnoreCase(local.getRol().getNombre())) {
            throw new IllegalArgumentException("Ese usuario no es un local");
        }

        return local;
    }

    /* =========================================================
       Utilidades
       ========================================================= */

    private Usuario obtenerEmpresa(Integer idEmpresa) {

        Usuario empresa = repositorioUsuario.findConRelaciones(idEmpresa)
                .orElseThrow(() -> new IllegalArgumentException("La empresa no existe"));

        if (empresa.getRol() == null
                || !"Empresa".equalsIgnoreCase(empresa.getRol().getNombre())) {
            throw new IllegalArgumentException(
                    "Solo una cuenta de empresa puede administrar locales");
        }

        if (empresa.getEstado() == null
                || !"Activo".equalsIgnoreCase(empresa.getEstado().getNombre())) {
            throw new IllegalStateException("La cuenta de la empresa está inactiva");
        }

        return empresa;
    }

    private int contarLocales(Integer idEmpresa) {
        return (int) repositorioUsuario
                .countByEmpresa_IdUsuarioAndRol_NombreIgnoreCaseAndEstado_NombreIgnoreCase(
                        idEmpresa, "Empleado", "Activo");
    }

    /** Locales cubiertos por licencias compradas y aún vigentes. */
    private int licenciasVigentes(Integer idEmpresa) {
        return (int) repositorioLicencia
                .localesVigentes(idEmpresa, OffsetDateTime.now());
    }

    /**
     * Ajusta los locales a los cupos disponibles: la membresía incluye el
     * primero y cada licencia vigente habilita uno más.
     *
     * <ul>
     *   <li>Los que sobran se inactivan y se marcan como bloqueados por
     *       licencia.</li>
     *   <li>Los que se habían bloqueado por licencia y ahora caben se
     *       reactivan, en orden (del más antiguo al más nuevo).</li>
     *   <li>Los que el administrador desactivó a mano no se tocan.</li>
     * </ul>
     */
    @Transactional
    public void sincronizarLocales(Integer idEmpresa) {

        List<Usuario> locales = localesOrdenados(idEmpresa);

        if (locales.isEmpty()) {
            return;
        }

        int permitidos = LOCALES_INCLUIDOS + licenciasVigentes(idEmpresa);

        for (int i = 0; i < locales.size(); i++) {

            Usuario local = locales.get(i);
            boolean cabe = i < permitidos;

            if (!cabe && estaActivo(local)) {

                local.setEstado(estadoInactivo());
                local.setBloqueadoPorLicencia(true);
                repositorioUsuario.save(local);

                // Saca de la sesión al local y a sus vendedores en el acto.
                cerrarSesionesDelLocal(local);

                registro.info("Local {} inactivado: la empresa {} ya no tiene "
                        + "licencia para él", local.getIdUsuario(), idEmpresa);

            } else if (cabe && !estaActivo(local) && local.isBloqueadoPorLicencia()) {

                local.setEstado(estadoActivo());
                local.setBloqueadoPorLicencia(false);
                repositorioUsuario.save(local);

                registro.info("Local {} reactivado: la empresa {} recuperó la "
                        + "licencia", local.getIdUsuario(), idEmpresa);
            }
        }
    }

    /** Revisa todas las empresas; la llama la tarea programada. */
    @Transactional
    public void sincronizarTodas() {
        repositorioUsuario.findByRol_NombreIgnoreCase("Empresa")
                .forEach(empresa -> sincronizarLocales(empresa.getIdUsuario()));
    }

    private List<Usuario> localesOrdenados(Integer idEmpresa) {
        return repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa).stream()
                .filter(cuenta -> cuenta.getRol() != null
                        && "Empleado".equalsIgnoreCase(cuenta.getRol().getNombre()))
                .sorted(Comparator.comparing(Usuario::getIdUsuario))
                .toList();
    }

    private static boolean estaActivo(Usuario usuario) {
        return usuario.getEstado() != null
                && "Activo".equalsIgnoreCase(usuario.getEstado().getNombre());
    }

    /**
     * Cierra las sesiones abiertas del local y de sus vendedores. La sesión
     * HTTP se invalida en la siguiente petición (lo hace
     * {@link com.invenplay.demo.config.SesionUsuarioFilter}).
     */
    private void cerrarSesionesDelLocal(Usuario local) {

        try {
            sesionUnica.cerrarSesionesDe(local.getIdUsuario());

            repositorioUsuario.findVendedoresDeEmpleado(local.getIdUsuario())
                    .forEach(vendedor -> sesionUnica.cerrarSesionesDe(
                            vendedor.getIdUsuario()));

        } catch (RuntimeException error) {
            registro.warn("No se pudieron cerrar las sesiones del local {}: {}",
                    local.getIdUsuario(), error.getMessage());
        }
    }

    private Estado estadoInactivo() {
        return repositorioEstado.findByNombreIgnoreCase("Inactivo")
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el estado Inactivo"));
    }

    private Estado estadoActivo() {
        return repositorioEstado.findByNombreIgnoreCase("Activo")
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el estado Activo"));
    }

    private Optional<Usuario> primerLocal(Integer idEmpresa) {

        List<Usuario> cuentas = repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa);

        return cuentas.stream()
                .filter(cuenta -> cuenta.getRol() != null
                        && "Empleado".equalsIgnoreCase(cuenta.getRol().getNombre()))
                .filter(EmpresaEquipoServicio::estaActivo)
                .min(Comparator.comparing(Usuario::getIdUsuario));
    }

    private static boolean suscripcionVigente(Usuario empresa) {
        return empresa.getFechaFinSuscripcion() != null
                && empresa.getFechaFinSuscripcion().isAfter(OffsetDateTime.now());
    }

    private static int diasRestantes(Usuario empresa) {

        if (!suscripcionVigente(empresa)) {
            return 0;
        }

        long dias = Duration.between(OffsetDateTime.now(),
                empresa.getFechaFinSuscripcion()).toDays();

        return (int) Math.max(0, dias);
    }

    private static void exigirMembresia(Usuario empresa) {
        if (!suscripcionVigente(empresa)) {
            throw new IllegalStateException(
                    "Tu membresía no está activa. Compra días en la pestaña "
                    + "Suscripción para crear locales y vendedores.");
        }
    }

    private Usuario construirCuenta(CrearCuentaEquipoRequest solicitud,
                                    String rolBuscado,
                                    String etiqueta) {

        if (solicitud == null) {
            throw new IllegalArgumentException("Faltan los datos de la cuenta");
        }

        String nombre = requerido(solicitud.nombre(), etiqueta + " necesita un nombre");

        if (nombre.length() < 3 || nombre.length() > 120) {
            throw new IllegalArgumentException(
                    "El nombre debe tener entre 3 y 120 caracteres");
        }

        String correo = requerido(solicitud.correo(), "El correo es obligatorio")
                .toLowerCase(java.util.Locale.ROOT);

        if (correo.length() > 120 || !CORREO.matcher(correo).matches()) {
            throw new IllegalArgumentException("Escribe un correo válido");
        }

        if (repositorioUsuario.findByCorreoIgnoreCase(correo).isPresent()) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese correo");
        }

        String telefono = opcional(solicitud.telefono(), 20, "El teléfono");

        String clave = solicitud.contrasena();

        PoliticaContrasena.validar(clave);

        Rol rol = repositorioRol.findByNombreIgnoreCase(rolBuscado)
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el rol " + rolBuscado));

        Estado estado = repositorioEstado.findByNombreIgnoreCase("Activo")
                .orElseThrow(() -> new IllegalStateException(
                        "La base no tiene el estado Activo"));

        Usuario cuenta = new Usuario();
        cuenta.setNombreEmpresa(nombre);
        cuenta.setCorreo(correo);
        cuenta.setContrasena(contrasenaServicio.hashear(clave));
        cuenta.setTelefono(telefono);
        cuenta.setRol(rol);
        cuenta.setEstado(estado);

        return cuenta;
    }

    private static String requerido(String valor, String mensaje) {

        String limpio = valor == null ? "" : valor.trim();

        if (limpio.isEmpty()) {
            throw new IllegalArgumentException(mensaje);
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
}
