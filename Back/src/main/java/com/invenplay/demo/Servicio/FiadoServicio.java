package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.Fiado;
import com.invenplay.demo.BD.FiadoDto;
import com.invenplay.demo.BD.FiadoRequest;
import com.invenplay.demo.BD.FiadoResumenDto;
import com.invenplay.demo.BD.FiadosDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.Repositorio.RepositorioFiado;
import com.invenplay.demo.Repositorio.RepositorioVenta;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Ventas fiadas: se crean junto con la venta y se cobran después.
 */
@Service
public class FiadoServicio {

    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_PAGADO = "PAGADO";
    public static final String ESTADO_DEVUELTO = "DEVUELTO";

    public static final String MEDIO_FISICO = CajaServicio.MEDIO_FISICO;
    public static final String MEDIO_DIGITAL = CajaServicio.MEDIO_DIGITAL;

    private final RepositorioFiado repositorioFiado;
    private final RepositorioVenta repositorioVenta;
    private final CajaServicio cajaServicio;
    private final ZonaHoraria zonaNegocio;

    public FiadoServicio(RepositorioFiado repositorioFiado,
                         RepositorioVenta repositorioVenta,
                         CajaServicio cajaServicio,
                         ZonaHoraria zonaNegocio) {
        this.repositorioFiado = repositorioFiado;
        this.repositorioVenta = repositorioVenta;
        this.cajaServicio = cajaServicio;
        this.zonaNegocio = zonaNegocio;
    }

    /**
     * Crea la deuda de una venta fiada. La venta ya debe estar guardada con
     * estado PENDIENTE.
     */
    @Transactional
    public Fiado registrar(Venta venta, FiadoRequest solicitud,
                           Usuario vendedor) {

        if (venta == null || venta.getIdVenta() == null) {
            throw new IllegalArgumentException(
                    "La venta fiada no está guardada");
        }
        if (solicitud == null) {
            throw new IllegalArgumentException(
                    "Indica quién pide que le fíen la venta");
        }

        String nombre = exigir(solicitud.getDeudorNombre(),
                "Escribe el nombre de quien pide el crédito", 120);

        Fiado fiado = new Fiado();
        fiado.setUsuario(venta.getUsuario());
        fiado.setEmpleado(venta.getEmpleado());
        fiado.setVenta(venta);
        fiado.setVendedor(vendedor);
        fiado.setDeudorNombre(nombre);
        fiado.setDeudorDocumento(opcional(solicitud.getDeudorDocumento(), 30));
        fiado.setDeudorTelefono(opcional(solicitud.getDeudorTelefono(), 30));
        fiado.setNota(opcional(solicitud.getNota(), 300));
        fiado.setMonto(venta.getTotal() != null
                ? venta.getTotal().setScale(2)
                : BigDecimal.ZERO);
        fiado.setMontoPagado(BigDecimal.ZERO);
        fiado.setFecha(venta.getFecha() != null
                ? venta.getFecha()
                : OffsetDateTime.now(zonaNegocio.zona()));
        fiado.setFechaVencimiento(solicitud.getFechaVencimiento());
        fiado.setEstado(ESTADO_PENDIENTE);

        return repositorioFiado.saveAndFlush(fiado);
    }

    /**
     * Cobra un fiado, completo o un abono. El dinero entra a la caja del
     * local en el medio elegido y la venta solo queda PAGADA cuando se
     * cubre el total.
     *
     * @param montoSolicitado null para cobrar todo el saldo
     * @param idLocalPermitido null si la empresa cobra cualquier local; el
     *                         id del local si cobra un empleado.
     */
    @Transactional
    public Fiado pagar(Integer idFiado, String medioPago,
                       BigDecimal montoSolicitado,
                       Integer idEmpresa, Integer idLocalPermitido) {

        Fiado fiado = repositorioFiado.findConRelaciones(idFiado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El crédito no existe"));

        if (!fiado.getUsuario().getIdUsuario().equals(idEmpresa)) {
            throw new IllegalArgumentException("El crédito no pertenece a tu empresa");
        }

        if (idLocalPermitido != null
                && !fiado.getEmpleado().getIdUsuario().equals(idLocalPermitido)) {
            throw new IllegalArgumentException(
                    "El crédito no pertenece a tu local");
        }

        if (!ESTADO_PENDIENTE.equalsIgnoreCase(fiado.getEstado())) {
            throw new IllegalArgumentException("Ese crédito ya está pagado");
        }

        String medio = medioPago == null ? "" : medioPago.trim().toUpperCase();

        if (!MEDIO_FISICO.equals(medio) && !MEDIO_DIGITAL.equals(medio)) {
            throw new IllegalArgumentException(
                    "Indica si el pago fue en efectivo o digital");
        }

        BigDecimal total = fiado.getMonto() != null
                ? fiado.getMonto()
                : BigDecimal.ZERO;
        BigDecimal pagado = fiado.getMontoPagado() != null
                ? fiado.getMontoPagado()
                : BigDecimal.ZERO;

        BigDecimal saldo = total.subtract(pagado).setScale(2);

        if (saldo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Ese crédito ya no tiene saldo");
        }

        BigDecimal pago = montoSolicitado != null
                ? montoSolicitado
                : saldo;

        if (pago.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    "El monto admite máximo 2 decimales");
        }

        pago = pago.setScale(2);

        if (pago.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "El monto a cobrar debe ser mayor a cero");
        }
        if (pago.compareTo(saldo) > 0) {
            throw new IllegalArgumentException(
                    "El monto supera el saldo pendiente de "
                            + saldo.toPlainString());
        }

        BigDecimal nuevoPagado = pagado.add(pago);
        fiado.setMontoPagado(nuevoPagado);

        boolean completo = nuevoPagado.compareTo(total) >= 0;

        if (completo) {
            fiado.setEstado(ESTADO_PAGADO);
            fiado.setFechaPago(OffsetDateTime.now(zonaNegocio.zona()));
            fiado.setMedioPago(medio);

            Venta venta = fiado.getVenta();
            if (venta != null) {
                venta.setEstadoPago("PAGADA");
                venta.setMetodoPago(MEDIO_FISICO.equals(medio)
                        ? "EFECTIVO"
                        : "DIGITAL");
                repositorioVenta.save(venta);
            }
        }

        cajaServicio.registrarPagoFiado(fiado, medio, pago);

        return repositorioFiado.saveAndFlush(fiado);
    }

    /**
     * Fiados de la empresa, de un local o de un vendedor concreto. El
     * resumen siempre incluye pendientes y pagados del alcance completo; la
     * lista se filtra por {@code estado} si se indica.
     */
    @Transactional(readOnly = true)
    public FiadosDto listar(Integer idEmpresa, Integer idLocal,
                            Integer idVendedor, String estado) {

        String filtroEstado = normalizarEstado(estado);

        List<Fiado> todos = repositorioFiado.buscar(
                idEmpresa, filtro(idLocal), filtro(idVendedor), "");

        FiadoResumenDto resumen = resumen(todos);

        List<FiadoDto> fila = todos.stream()
                .filter(fiado -> filtroEstado.isEmpty()
                        || filtroEstado.equalsIgnoreCase(fiado.getEstado()))
                .map(this::aDto)
                .toList();

        return new FiadosDto(resumen, fila);
    }

    private FiadoResumenDto resumen(List<Fiado> fiados) {
        long pendientes = 0;
        long pagados = 0;
        BigDecimal montoPendiente = BigDecimal.ZERO;
        BigDecimal montoCobrado = BigDecimal.ZERO;

        for (Fiado fiado : fiados) {
            if (ESTADO_DEVUELTO.equalsIgnoreCase(fiado.getEstado())) {
                continue;
            }

            BigDecimal total = fiado.getMonto() != null
                    ? fiado.getMonto()
                    : BigDecimal.ZERO;
            BigDecimal pagado = fiado.getMontoPagado() != null
                    ? fiado.getMontoPagado()
                    : BigDecimal.ZERO;
            BigDecimal saldo = total.subtract(pagado);

            montoCobrado = montoCobrado.add(pagado);

            if (ESTADO_PAGADO.equalsIgnoreCase(fiado.getEstado())
                    || saldo.compareTo(BigDecimal.ZERO) <= 0) {
                pagados++;
            } else {
                pendientes++;
                montoPendiente = montoPendiente.add(saldo);
            }
        }

        return new FiadoResumenDto(
                pendientes,
                montoPendiente.setScale(2),
                pagados,
                montoCobrado.setScale(2));
    }

    private FiadoDto aDto(Fiado fiado) {
        Usuario local = fiado.getEmpleado();
        Usuario vendedor = fiado.getVendedor();

        BigDecimal total = fiado.getMonto() != null
                ? fiado.getMonto()
                : BigDecimal.ZERO;
        BigDecimal pagado = fiado.getMontoPagado() != null
                ? fiado.getMontoPagado()
                : BigDecimal.ZERO;

        return new FiadoDto(
                fiado.getIdFiado(),
                fiado.getVenta() != null ? fiado.getVenta().getIdVenta() : null,
                fiado.getDeudorNombre(),
                fiado.getDeudorDocumento(),
                fiado.getDeudorTelefono(),
                fiado.getNota(),
                total,
                pagado,
                total.subtract(pagado).setScale(2),
                fiado.getFecha(),
                fiado.getFechaVencimiento(),
                fiado.getEstado(),
                fiado.getFechaPago(),
                fiado.getMedioPago(),
                local != null ? local.getIdUsuario() : null,
                nombre(local),
                vendedor != null ? vendedor.getIdUsuario() : null,
                nombre(vendedor));
    }

    private String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return "";
        }

        String valor = estado.trim().toUpperCase();

        if (!ESTADO_PENDIENTE.equals(valor)
                && !ESTADO_PAGADO.equals(valor)
                && !ESTADO_DEVUELTO.equals(valor)) {
            throw new IllegalArgumentException(
                    "El estado debe ser PENDIENTE, PAGADO o DEVUELTO");
        }

        return valor;
    }

    private int filtro(Integer id) {
        return id != null ? id : 0;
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

    private String exigir(String valor, String mensaje, int maximo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        String limpio = valor.trim();
        return limpio.length() > maximo ? limpio.substring(0, maximo) : limpio;
    }

    private String opcional(String valor, int maximo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.length() > maximo ? limpio.substring(0, maximo) : limpio;
    }
}
