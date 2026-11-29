package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CajaDetalleDto;
import com.invenplay.demo.BD.CajaMovimiento;
import com.invenplay.demo.BD.CajaMovimientoDto;
import com.invenplay.demo.BD.CajaMovimientoRequest;
import com.invenplay.demo.BD.CajaResumenDto;
import com.invenplay.demo.BD.Fiado;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.Repositorio.RepositorioCajaMovimiento;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Caja de cada local, separada en dinero físico y digital.
 *
 * <p>Las ventas pagadas en efectivo o digital y los fiados cobrados generan
 * movimientos automáticos. El empleado puede sumar ingresos o retiros
 * manuales. El saldo es la suma de los montos con signo.</p>
 */
@Service
public class CajaServicio {

    public static final String MEDIO_FISICO = "FISICO";
    public static final String MEDIO_DIGITAL = "DIGITAL";

    public static final String TIPO_VENTA = "VENTA";
    public static final String TIPO_PAGO_FIADO = "PAGO_FIADO";
    public static final String TIPO_INGRESO = "INGRESO";
    public static final String TIPO_RETIRO = "RETIRO";

    private static final int MAX_MOVIMIENTOS = 100;

    private final RepositorioCajaMovimiento repositorioCaja;
    private final RepositorioUsuario repositorioUsuario;
    private final ZonaHoraria zonaNegocio;

    public CajaServicio(RepositorioCajaMovimiento repositorioCaja,
                        RepositorioUsuario repositorioUsuario,
                        ZonaHoraria zonaNegocio) {
        this.repositorioCaja = repositorioCaja;
        this.repositorioUsuario = repositorioUsuario;
        this.zonaNegocio = zonaNegocio;
    }

    @Transactional(readOnly = true)
    public CajaResumenDto obtenerResumen(Integer idEmpresa, Integer idEmpleado) {
        BigDecimal fisico = valor(repositorioCaja.sumarPorMedio(
                idEmpresa, idEmpleado, MEDIO_FISICO));
        BigDecimal digital = valor(repositorioCaja.sumarPorMedio(
                idEmpresa, idEmpleado, MEDIO_DIGITAL));

        return new CajaResumenDto(
                fisico.setScale(2),
                digital.setScale(2),
                fisico.add(digital).setScale(2));
    }

    @Transactional(readOnly = true)
    public List<CajaMovimientoDto> listarMovimientos(Integer idEmpresa,
                                                     Integer idEmpleado) {
        return repositorioCaja
                .listar(idEmpresa, idEmpleado,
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

        return new CajaDetalleDto(
                idEmpleado,
                nombre(local),
                obtenerResumen(idEmpresa, idEmpleado),
                listarMovimientos(idEmpresa, idEmpleado));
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
                "Pago fiado #" + fiado.getIdFiado()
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

        BigDecimal monto = solicitud.getMonto();

        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "El monto debe ser mayor a cero");
        }
        if (monto.compareTo(new BigDecimal("999999999.99")) > 0) {
            throw new IllegalArgumentException("El monto es demasiado grande");
        }
        if (monto.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "El monto admite máximo 2 decimales");
        }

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

        if (local.getEmpresa() == null
                || !local.getEmpresa().getIdUsuario().equals(idEmpresa)) {
            throw new IllegalArgumentException(
                    "El local no pertenece a tu empresa");
        }

        // Un retiro nunca puede dejar en negativo el medio elegido. Se
        // bloquea la fila del local para que dos retiros simultáneos no
        // pasen la validación con el mismo saldo.
        if (TIPO_RETIRO.equals(tipo)) {
            BigDecimal disponible = valor(repositorioCaja.sumarPorMedio(
                    idEmpresa, idEmpleado, medio));

            if (monto.compareTo(disponible) > 0) {
                throw new IllegalArgumentException(
                        "No puedes retirar más de lo que hay en la caja "
                                + (MEDIO_FISICO.equals(medio)
                                        ? "física"
                                        : "digital")
                                + ". Disponible: $"
                                + disponible.setScale(2).toPlainString());
            }
        }

        BigDecimal firmado = TIPO_RETIRO.equals(tipo)
                ? monto.negate()
                : monto;

        return registrar(empresa, local, null, tipo, medio, firmado,
                descripcion, OffsetDateTime.now(zonaNegocio.zona()));
    }

    private CajaMovimiento registrar(Usuario empresa, Usuario local,
                                     Venta venta, String tipo, String medio,
                                     BigDecimal monto, String descripcion,
                                     OffsetDateTime fecha) {

        CajaMovimiento movimiento = new CajaMovimiento();
        movimiento.setUsuario(empresa);
        movimiento.setEmpleado(local);
        movimiento.setVenta(venta);
        movimiento.setTipo(tipo);
        movimiento.setMedio(medio);
        movimiento.setMonto(monto.setScale(2));
        movimiento.setDescripcion(descripcion);
        movimiento.setFecha(fecha != null
                ? fecha
                : OffsetDateTime.now(zonaNegocio.zona()));

        return repositorioCaja.saveAndFlush(movimiento);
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
