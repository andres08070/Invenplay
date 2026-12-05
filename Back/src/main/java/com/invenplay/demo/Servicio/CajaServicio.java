package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CajaAperturaRequest;
import com.invenplay.demo.BD.CajaCierreRequest;
import com.invenplay.demo.BD.CajaDetalleDto;
import com.invenplay.demo.BD.CajaMovimiento;
import com.invenplay.demo.BD.CajaMovimientoDto;
import com.invenplay.demo.BD.CajaMovimientoRequest;
import com.invenplay.demo.BD.CajaResumenDto;
import com.invenplay.demo.BD.CajaSesion;
import com.invenplay.demo.BD.CajaSesionDto;
import com.invenplay.demo.BD.Fiado;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.Repositorio.RepositorioCajaMovimiento;
import com.invenplay.demo.Repositorio.RepositorioCajaSesion;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Caja de cada local, separada en dinero físico y digital.
 *
 * <p>La caja trabaja por sesiones: al abrir se guarda el fondo inicial, los
 * movimientos se acumulan en esa sesión y al cerrar se congelan el esperado,
 * el contado y la diferencia. Si un local vuelve a vender sin abrir una
 * sesión, se abre una nueva tomando como fondo el último conteo cerrado.</p>
 */
@Service
public class CajaServicio {

    public static final String MEDIO_FISICO = "FISICO";
    public static final String MEDIO_DIGITAL = "DIGITAL";

    public static final String TIPO_VENTA = "VENTA";
    public static final String TIPO_PAGO_FIADO = "PAGO_FIADO";
    public static final String TIPO_INGRESO = "INGRESO";
    public static final String TIPO_RETIRO = "RETIRO";
    public static final String TIPO_DEVOLUCION = "DEVOLUCION";

    private static final int MAX_MOVIMIENTOS = 100;
    private static final BigDecimal MONTO_MAXIMO = new BigDecimal("999999999.99");

    private final RepositorioCajaMovimiento repositorioCaja;
    private final RepositorioCajaSesion repositorioSesion;
    private final RepositorioUsuario repositorioUsuario;
    private final ZonaHoraria zonaNegocio;

    public CajaServicio(RepositorioCajaMovimiento repositorioCaja,
                        RepositorioCajaSesion repositorioSesion,
                        RepositorioUsuario repositorioUsuario,
                        ZonaHoraria zonaNegocio) {
        this.repositorioCaja = repositorioCaja;
        this.repositorioSesion = repositorioSesion;
        this.repositorioUsuario = repositorioUsuario;
        this.zonaNegocio = zonaNegocio;
    }

    @Transactional(readOnly = true)
    public CajaResumenDto obtenerResumen(Integer idEmpresa, Integer idEmpleado) {
        Optional<CajaSesion> abierta = sesionAbierta(idEmpleado);

        if (abierta.isPresent()) {
            return resumenSesion(abierta.get());
        }

        Optional<CajaSesion> cerrada = ultimaCerrada(idEmpleado);

        if (cerrada.isPresent()) {
            return resumenContado(cerrada.get());
        }

        return new CajaResumenDto(
                BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2));
    }

    @Transactional(readOnly = true)
    public List<CajaMovimientoDto> listarMovimientos(Integer idEmpresa,
                                                     Integer idEmpleado) {
        CajaSesion sesion = sesionActual(idEmpleado);

        if (sesion == null) {
            return List.of();
        }

        return repositorioCaja
                .listarPorSesion(sesion.getIdSesion(),
                        PageRequest.of(0, MAX_MOVIMIENTOS))
                .stream()
                .map(this::aDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CajaDetalleDto obtenerDetalle(Integer idEmpresa, Integer idEmpleado) {
        Usuario local = repositorioUsuario.findByIdUsuario(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local no existe"));

        Optional<CajaSesion> abierta = sesionAbierta(idEmpleado);
        CajaSesion actual = abierta.orElseGet(
                () -> ultimaCerrada(idEmpleado).orElse(null));

        CajaResumenDto resumen;

        if (actual == null) {
            resumen = new CajaResumenDto(
                    BigDecimal.ZERO.setScale(2),
                    BigDecimal.ZERO.setScale(2),
                    BigDecimal.ZERO.setScale(2));
        } else if (abierta.isPresent()) {
            resumen = resumenSesion(actual);
        } else {
            resumen = resumenContado(actual);
        }

        List<CajaMovimientoDto> movimientos = actual == null
                ? List.of()
                : repositorioCaja
                        .listarPorSesion(actual.getIdSesion(),
                                PageRequest.of(0, MAX_MOVIMIENTOS))
                        .stream()
                        .map(this::aDto)
                        .toList();

        List<CajaSesionDto> cierres = repositorioSesion
                .findTop10ByEmpleado_IdUsuarioAndEstadoOrderByFechaCierreDesc(
                        idEmpleado, CajaSesion.ESTADO_CERRADA)
                .stream()
                .map(this::aDto)
                .toList();

        return new CajaDetalleDto(
                idEmpleado,
                nombre(local),
                resumen,
                movimientos,
                actual != null ? aDto(actual) : null,
                cierres);
    }

    /** Abre una caja con el fondo inicial indicado. */
    @Transactional
    public CajaSesionDto abrir(Integer idEmpresa, Integer idEmpleado,
                               CajaAperturaRequest solicitud) {

        Usuario empresa = repositorioUsuario.findByIdUsuario(idEmpresa)
                .orElseThrow(() -> new IllegalArgumentException(
                        "La empresa no existe"));
        Usuario local = repositorioUsuario.findByIdParaCaja(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local no existe"));

        validarLocal(empresa, local);

        if (sesionAbierta(idEmpleado).isPresent()) {
            throw new IllegalArgumentException(
                    "Ya hay una caja abierta en este local");
        }

        BigDecimal fondoFisico = montoNoNegativo(
                solicitud != null ? solicitud.getFondoFisico() : null,
                "fondo físico");
        BigDecimal fondoDigital = montoNoNegativo(
                solicitud != null ? solicitud.getFondoDigital() : null,
                "fondo digital");

        CajaSesion sesion = new CajaSesion();
        sesion.setUsuario(empresa);
        sesion.setEmpleado(local);
        sesion.setEstado(CajaSesion.ESTADO_ABIERTA);
        sesion.setFechaApertura(OffsetDateTime.now(zonaNegocio.zona()));
        sesion.setSaldoInicialFisico(fondoFisico);
        sesion.setSaldoInicialDigital(fondoDigital);

        return aDto(repositorioSesion.saveAndFlush(sesion));
    }

    /** Cierra la caja abierta y guarda el conteo y la diferencia. */
    @Transactional
    public CajaSesionDto cerrar(Integer idEmpresa, Integer idEmpleado,
                                CajaCierreRequest solicitud) {

        // Se bloquea el local antes de leer el esperado para que ninguna
        // venta o pago pueda agregar movimientos mientras se cierra.
        Usuario local = repositorioUsuario.findByIdParaCaja(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local no existe"));

        CajaSesion sesion = sesionAbierta(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No hay una caja abierta en este local"));

        validarLocal(sesion.getUsuario(), local);

        CajaResumenDto esperado = resumenSesion(sesion);

        BigDecimal contadoFisico = montoNoNegativo(
                solicitud != null ? solicitud.getContadoFisico() : null,
                "contado físico");
        BigDecimal contadoDigital = montoNoNegativo(
                solicitud != null ? solicitud.getContadoDigital() : null,
                "contado digital");

        sesion.setEsperadoFisico(esperado.fisico());
        sesion.setEsperadoDigital(esperado.digital());
        sesion.setContadoFisico(contadoFisico);
        sesion.setContadoDigital(contadoDigital);
        sesion.setDiferenciaFisico(
                contadoFisico.subtract(esperado.fisico()).setScale(2));
        sesion.setDiferenciaDigital(
                contadoDigital.subtract(esperado.digital()).setScale(2));
        sesion.setNotas(notas(solicitud != null
                ? solicitud.getNotas()
                : null));
        sesion.setEstado(CajaSesion.ESTADO_CERRADA);
        sesion.setFechaCierre(OffsetDateTime.now(zonaNegocio.zona()));

        return aDto(repositorioSesion.saveAndFlush(sesion));
    }

    /** Cierres de un periodo para la pantalla y el reporte comparativo. */
    @Transactional(readOnly = true)
    public List<CajaSesionDto> listarCierres(Integer idEmpresa,
                                             Integer idEmpleado,
                                             LocalDate desde,
                                             LocalDate hasta) {

        LocalDate finDia = hasta != null ? hasta : zonaNegocio.hoy();
        LocalDate inicioDia = desde != null
                ? desde
                : finDia.minusDays(29);

        return repositorioSesion.buscarCierres(
                        idEmpresa,
                        idEmpleado != null ? idEmpleado : 0,
                        zonaNegocio.inicioDelDia(inicioDia),
                        zonaNegocio.inicioDelDia(finDia.plusDays(1)))
                .stream()
                .map(this::aDto)
                .toList();
    }

    /**
     * Registra el dinero de una venta pagada. Las ventas fiadas no entran a
     * la caja hasta que se cobran.
     */
    @Transactional
    public void registrarVenta(Venta venta, String metodoPago) {
        if (venta == null || venta.getEmpleado() == null
                || venta.getUsuario() == null) {
            return;
        }

        String medio = medioDeVenta(metodoPago);

        if (medio == null || venta.getTotal() == null
                || venta.getTotal().compareTo(BigDecimal.ZERO) == 0) {
            return;
        }

        registrar(venta.getUsuario(), venta.getEmpleado(), venta,
                TIPO_VENTA, medio, venta.getTotal(),
                "Venta #" + venta.getIdVenta(), venta.getFecha());
    }

    /** Registra la salida de dinero de una devolución total. */
    @Transactional
    public void registrarDevolucion(Venta venta, String medio, BigDecimal monto,
                                    String descripcion) {
        if (venta == null || venta.getEmpleado() == null
                || venta.getUsuario() == null) {
            return;
        }
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        if (!MEDIO_FISICO.equals(medio) && !MEDIO_DIGITAL.equals(medio)) {
            throw new IllegalArgumentException(
                    "El reembolso debe ser FISICO o DIGITAL");
        }

        registrar(venta.getUsuario(), venta.getEmpleado(), venta,
                TIPO_DEVOLUCION, medio, monto.negate(),
                descripcion, OffsetDateTime.now(zonaNegocio.zona()));
    }

    /** Registra el cobro (total o abono) de un fiado en el medio elegido. */
    @Transactional
    public void registrarPagoFiado(Fiado fiado, String medio, BigDecimal monto) {
        if (fiado == null || fiado.getEmpleado() == null
                || fiado.getUsuario() == null) {
            return;
        }
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        registrar(fiado.getUsuario(), fiado.getEmpleado(), fiado.getVenta(),
                TIPO_PAGO_FIADO, medio, monto,
                "Pago crédito #" + fiado.getIdFiado()
                        + " · " + fiado.getDeudorNombre(),
                OffsetDateTime.now(zonaNegocio.zona()));
    }

    /** Ingreso o retiro manual de la caja del empleado. */
    @Transactional
    public CajaMovimiento registrarManual(Integer idEmpresa,
                                          Integer idEmpleado,
                                          CajaMovimientoRequest solicitud) {

        if (solicitud == null) {
            throw new IllegalArgumentException("No se recibió el movimiento");
        }

        String tipo = solicitud.getTipo() == null
                ? ""
                : solicitud.getTipo().trim().toUpperCase();

        if (!TIPO_INGRESO.equals(tipo) && !TIPO_RETIRO.equals(tipo)) {
            throw new IllegalArgumentException(
                    "El tipo debe ser INGRESO o RETIRO");
        }

        String medio = solicitud.getMedio() == null
                ? ""
                : solicitud.getMedio().trim().toUpperCase();

        if (!MEDIO_FISICO.equals(medio) && !MEDIO_DIGITAL.equals(medio)) {
            throw new IllegalArgumentException(
                    "El medio debe ser FISICO o DIGITAL");
        }

        BigDecimal monto = validarMonto(solicitud.getMonto());

        String descripcion = solicitud.getDescripcion() == null
                ? ""
                : solicitud.getDescripcion().trim();

        if (descripcion.length() < 3) {
            throw new IllegalArgumentException(
                    "Escribe una descripción (mínimo 3 caracteres)");
        }
        if (descripcion.length() > 200) {
            descripcion = descripcion.substring(0, 200);
        }

        Usuario empresa = repositorioUsuario.findByIdUsuario(idEmpresa)
                .orElseThrow(() -> new IllegalArgumentException(
                        "La empresa no existe"));
        Usuario local = repositorioUsuario.findByIdParaCaja(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local no existe"));

        validarLocal(empresa, local);

        CajaSesion sesion = sesionParaMovimiento(empresa, local);

        if (TIPO_RETIRO.equals(tipo)) {
            CajaResumenDto disponible = resumenSesion(sesion);
            BigDecimal saldo = MEDIO_FISICO.equals(medio)
                    ? disponible.fisico()
                    : disponible.digital();

            if (monto.compareTo(saldo) > 0) {
                throw new IllegalArgumentException(
                        "No puedes retirar más de lo que hay en la caja "
                                + (MEDIO_FISICO.equals(medio)
                                        ? "física"
                                        : "digital")
                                + ". Disponible: $"
                                + saldo.setScale(2).toPlainString());
            }
        }

        BigDecimal firmado = TIPO_RETIRO.equals(tipo)
                ? monto.negate()
                : monto;

        return registrar(empresa, local, null, tipo, medio, firmado,
                descripcion, OffsetDateTime.now(zonaNegocio.zona()), sesion);
    }

    private CajaSesion sesionActual(Integer idEmpleado) {
        Optional<CajaSesion> abierta = sesionAbierta(idEmpleado);

        if (abierta.isPresent()) {
            return abierta.get();
        }

        return ultimaCerrada(idEmpleado).orElse(null);
    }

    private Optional<CajaSesion> sesionAbierta(Integer idEmpleado) {
        return repositorioSesion
                .findFirstByEmpleado_IdUsuarioAndEstadoOrderByFechaAperturaDesc(
                        idEmpleado, CajaSesion.ESTADO_ABIERTA);
    }

    private Optional<CajaSesion> ultimaCerrada(Integer idEmpleado) {
        return repositorioSesion
                .findFirstByEmpleado_IdUsuarioAndEstadoOrderByFechaCierreDesc(
                        idEmpleado, CajaSesion.ESTADO_CERRADA);
    }

    /**
     * Devuelve la sesión abierta o crea una nueva con el último conteo como
     * fondo, para que una venta no quede fuera de la caja.
     */
    private CajaSesion sesionParaMovimiento(Usuario empresa, Usuario local) {
        Optional<CajaSesion> abierta = sesionAbierta(local.getIdUsuario());

        if (abierta.isPresent()) {
            return abierta.get();
        }

        BigDecimal fondoFisico = BigDecimal.ZERO;
        BigDecimal fondoDigital = BigDecimal.ZERO;

        Optional<CajaSesion> anterior = ultimaCerrada(local.getIdUsuario());

        if (anterior.isPresent()) {
            fondoFisico = valor(anterior.get().getContadoFisico());
            fondoDigital = valor(anterior.get().getContadoDigital());
        }

        CajaSesion sesion = new CajaSesion();
        sesion.setUsuario(empresa);
        sesion.setEmpleado(local);
        sesion.setEstado(CajaSesion.ESTADO_ABIERTA);
        sesion.setFechaApertura(OffsetDateTime.now(zonaNegocio.zona()));
        sesion.setSaldoInicialFisico(fondoFisico.setScale(2));
        sesion.setSaldoInicialDigital(fondoDigital.setScale(2));

        return repositorioSesion.saveAndFlush(sesion);
    }

    private CajaMovimiento registrar(Usuario empresa, Usuario local,
                                     Venta venta, String tipo, String medio,
                                     BigDecimal monto, String descripcion,
                                     OffsetDateTime fecha) {

        // Todas las entradas de caja bloquean el mismo local. Así la
        // creación de la sesión y el cierre quedan serializados con las
        // ventas y los pagos de fiados.
        Usuario localBloqueado = repositorioUsuario
                .findByIdParaCaja(local.getIdUsuario())
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local no existe"));

        return registrar(empresa, localBloqueado, venta, tipo, medio, monto,
                descripcion, fecha,
                sesionParaMovimiento(empresa, localBloqueado));
    }

    private CajaMovimiento registrar(Usuario empresa, Usuario local,
                                     Venta venta, String tipo, String medio,
                                     BigDecimal monto, String descripcion,
                                     OffsetDateTime fecha, CajaSesion sesion) {

        CajaMovimiento movimiento = new CajaMovimiento();
        movimiento.setUsuario(empresa);
        movimiento.setEmpleado(local);
        movimiento.setVenta(venta);
        movimiento.setSesion(sesion);
        movimiento.setTipo(tipo);
        movimiento.setMedio(medio);
        movimiento.setMonto(monto.setScale(2));
        movimiento.setDescripcion(descripcion);
        movimiento.setFecha(fecha != null
                ? fecha
                : OffsetDateTime.now(zonaNegocio.zona()));

        return repositorioCaja.saveAndFlush(movimiento);
    }

    private CajaResumenDto resumenSesion(CajaSesion sesion) {
        BigDecimal fisico = valor(sesion.getSaldoInicialFisico())
                .add(valor(repositorioCaja.sumarPorMedioSesion(
                        sesion.getIdSesion(), MEDIO_FISICO)))
                .setScale(2);
        BigDecimal digital = valor(sesion.getSaldoInicialDigital())
                .add(valor(repositorioCaja.sumarPorMedioSesion(
                        sesion.getIdSesion(), MEDIO_DIGITAL)))
                .setScale(2);

        return new CajaResumenDto(
                fisico,
                digital,
                fisico.add(digital).setScale(2));
    }

    private CajaResumenDto resumenContado(CajaSesion sesion) {
        BigDecimal fisico = valor(sesion.getContadoFisico()).setScale(2);
        BigDecimal digital = valor(sesion.getContadoDigital()).setScale(2);

        return new CajaResumenDto(
                fisico,
                digital,
                fisico.add(digital).setScale(2));
    }

    private CajaSesionDto aDto(CajaSesion sesion) {
        CajaResumenDto esperado;

        if (CajaSesion.ESTADO_ABIERTA.equals(sesion.getEstado())) {
            esperado = resumenSesion(sesion);
        } else {
            esperado = new CajaResumenDto(
                    valor(sesion.getEsperadoFisico()).setScale(2),
                    valor(sesion.getEsperadoDigital()).setScale(2),
                    valor(sesion.getEsperadoFisico())
                            .add(valor(sesion.getEsperadoDigital()))
                            .setScale(2));
        }

        Usuario local = sesion.getEmpleado();

        return new CajaSesionDto(
                sesion.getIdSesion(),
                local != null ? local.getIdUsuario() : null,
                nombre(local),
                sesion.getEstado(),
                sesion.getFechaApertura(),
                sesion.getFechaCierre(),
                sesion.getSaldoInicialFisico(),
                sesion.getSaldoInicialDigital(),
                esperado.fisico(),
                esperado.digital(),
                sesion.getContadoFisico(),
                sesion.getContadoDigital(),
                sesion.getDiferenciaFisico(),
                sesion.getDiferenciaDigital(),
                sesion.getNotas());
    }

    private void validarLocal(Usuario empresa, Usuario local) {
        if (empresa == null || local == null
                || local.getEmpresa() == null
                || !local.getEmpresa().getIdUsuario()
                        .equals(empresa.getIdUsuario())) {
            throw new IllegalArgumentException(
                    "El local no pertenece a tu empresa");
        }
    }

    private BigDecimal validarMonto(BigDecimal monto) {
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "El monto debe ser mayor a cero");
        }
        if (monto.compareTo(MONTO_MAXIMO) > 0) {
            throw new IllegalArgumentException("El monto es demasiado grande");
        }
        if (monto.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "El monto admite máximo 2 decimales");
        }
        return monto.setScale(2);
    }

    private BigDecimal montoNoNegativo(BigDecimal monto, String etiqueta) {
        if (monto == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (monto.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "El " + etiqueta + " no puede ser negativo");
        }
        if (monto.compareTo(MONTO_MAXIMO) > 0) {
            throw new IllegalArgumentException(
                    "El " + etiqueta + " es demasiado grande");
        }
        if (monto.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "El " + etiqueta + " admite máximo 2 decimales");
        }
        return monto.setScale(2);
    }

    private String notas(String notas) {
        if (notas == null) {
            return null;
        }
        String limpio = notas.trim();
        if (limpio.isEmpty()) {
            return null;
        }
        return limpio.length() > 300
                ? limpio.substring(0, 300)
                : limpio;
    }

    /** EFECTIVO -> FISICO, DIGITAL -> DIGITAL, FIADO -> sin movimiento. */
    public static String medioDeVenta(String metodoPago) {
        if (metodoPago == null) {
            return null;
        }
        if ("EFECTIVO".equalsIgnoreCase(metodoPago)) {
            return MEDIO_FISICO;
        }
        if ("DIGITAL".equalsIgnoreCase(metodoPago)) {
            return MEDIO_DIGITAL;
        }
        return null;
    }

    private CajaMovimientoDto aDto(CajaMovimiento movimiento) {
        return new CajaMovimientoDto(
                movimiento.getIdMovimiento(),
                movimiento.getTipo(),
                movimiento.getMedio(),
                movimiento.getMonto(),
                movimiento.getDescripcion(),
                movimiento.getFecha(),
                movimiento.getVenta() != null
                        ? movimiento.getVenta().getIdVenta()
                        : null);
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private String nombre(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return usuario.getNombreEmpresa() != null
                && !usuario.getNombreEmpresa().isBlank()
                        ? usuario.getNombreEmpresa()
                        : usuario.getCorreo();
    }
}
