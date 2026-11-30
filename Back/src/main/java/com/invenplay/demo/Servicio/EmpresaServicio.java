package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CajaResumenDto;
import com.invenplay.demo.BD.EmpleadoDto;
import com.invenplay.demo.BD.LocalInventarioDto;
import com.invenplay.demo.BD.LocalResumenDto;
import com.invenplay.demo.BD.ProductoInventarioDto;
import com.invenplay.demo.BD.ResumenInventarioDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.VentaDetalleDto;
import com.invenplay.demo.BD.VentaEmpresaDto;
import com.invenplay.demo.BD.VentaLocalDto;
import com.invenplay.demo.BD.VentasEmpresaDto;
import com.invenplay.demo.BD.VentasPorLocalDto;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Repositorio.RepositorioVenta;
import com.invenplay.demo.config.ZonaHoraria;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Datos de la empresa para su propio panel. La empresa solo consulta:
 * locales (empleados), inventario de cada local y ventas por local.
 */
@Service
public class EmpresaServicio {

    /** Valor de {@code idEmpleado} que significa "todas las ventas". */
    private static final int TODAS_LAS_VENTAS = 0;

    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioInventario repositorioInventario;
    private final RepositorioVenta repositorioVenta;
    private final InventarioServicio inventarioServicio;
    private final CajaServicio cajaServicio;
    private final ZonaHoraria zonaNegocio;

    public EmpresaServicio(RepositorioUsuario repositorioUsuario,
                           RepositorioInventario repositorioInventario,
                           RepositorioVenta repositorioVenta,
                           InventarioServicio inventarioServicio,
                           CajaServicio cajaServicio,
                           ZonaHoraria zonaNegocio) {
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioInventario = repositorioInventario;
        this.repositorioVenta = repositorioVenta;
        this.inventarioServicio = inventarioServicio;
        this.cajaServicio = cajaServicio;
        this.zonaNegocio = zonaNegocio;
    }

    /**
     * Empleados asociados a la empresa indicada. El id de la empresa sale
     * siempre de la sesión, nunca de un parámetro del cliente.
     */
    @Transactional(readOnly = true)
    public List<EmpleadoDto> listarEmpleados(Integer idEmpresa) {
        return repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa).stream()
                .map(usuario -> new EmpleadoDto(
                        usuario.getIdUsuario(),
                        usuario.getNombreEmpresa(),
                        usuario.getCorreo(),
                        usuario.getRol() != null ? usuario.getRol().getNombre() : null,
                        usuario.getEstado() != null ? usuario.getEstado().getNombre() : null,
                        usuario.getFechaRegistro() != null
                                ? usuario.getFechaRegistro().toString()
                                : null))
                .toList();
    }

    /**
     * Locales de la empresa con su inventario y sus ventas de los últimos
     * 30 días. Un vendedor no es un local con inventario propio, así que se
     * excluye de esta lista; sus ventas sí aparecen en el historial.
     */
    @Transactional(readOnly = true)
    public List<LocalResumenDto> listarLocales(Integer idEmpresa) {

        LocalDate hoy = zonaNegocio.hoy();
        OffsetDateTime inicioPeriodo = zonaNegocio.inicioDelDia(hoy.minusDays(29));
        OffsetDateTime inicioHoy = zonaNegocio.inicioDelDia(hoy);
        OffsetDateTime fin = zonaNegocio.inicioDelDia(hoy.plusDays(1));

        return repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa).stream()
                .filter(local -> local.getRol() != null
                        && "Empleado".equalsIgnoreCase(local.getRol().getNombre()))
                .map(local -> resumenDeLocal(local, idEmpresa,
                        inicioPeriodo, inicioHoy, fin))
                .toList();
    }

    /**
     * Inventario de un local. Valida que el local pertenezca a la empresa
     * de la sesión.
     */
    @Transactional(readOnly = true)
    public LocalInventarioDto inventarioLocal(Integer idEmpresa, Integer idEmpleado) {

        Usuario local = repositorioUsuario.findConRelaciones(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException("Local no encontrado"));

        if (local.getEmpresa() == null
                || !local.getEmpresa().getIdUsuario().equals(idEmpresa)
                || local.getRol() == null
                || !"Empleado".equalsIgnoreCase(local.getRol().getNombre())) {
            throw new IllegalArgumentException("El local no pertenece a tu empresa");
        }

        LocalDate hoy = zonaNegocio.hoy();
        OffsetDateTime inicioPeriodo = zonaNegocio.inicioDelDia(hoy.minusDays(29));
        OffsetDateTime inicioHoy = zonaNegocio.inicioDelDia(hoy);
        OffsetDateTime fin = zonaNegocio.inicioDelDia(hoy.plusDays(1));

        LocalResumenDto resumen = resumenDeLocal(local, idEmpresa,
                inicioPeriodo, inicioHoy, fin);

        List<ProductoInventarioDto> productos =
                inventarioServicio.listarPorLocal(idEmpresa, idEmpleado);

        ResumenInventarioDto resumenInventario =
                inventarioServicio.obtenerResumenLocal(idEmpresa, idEmpleado);

        return new LocalInventarioDto(resumen, productos, resumenInventario);
    }

    /** Ventas del periodo agrupadas por local. */
    @Transactional(readOnly = true)
    public VentasPorLocalDto ventasPorLocal(Integer idEmpresa, Integer dias) {
        int diasValidos = dias == null ? 30 : Math.max(1, Math.min(dias, 365));

        LocalDate hoy = zonaNegocio.hoy();
        OffsetDateTime inicio = zonaNegocio.inicioDelDia(hoy.minusDays(diasValidos - 1L));
        OffsetDateTime fin = zonaNegocio.inicioDelDia(hoy.plusDays(1));

        List<VentaLocalDto> locales = repositorioUsuario
                .findEmpleadosDeEmpresa(idEmpresa).stream()
                .filter(local -> local.getRol() != null
                        && "Empleado".equalsIgnoreCase(local.getRol().getNombre()))
                .map(local -> new VentaLocalDto(
                        local.getIdUsuario(),
                        local.getNombreEmpresa() != null
                                ? local.getNombreEmpresa()
                                : local.getCorreo(),
                        valor(repositorioVenta.sumarTotalEntre(
                                idEmpresa, local.getIdUsuario(), 0, inicio, fin)),
                        repositorioVenta
                                .contarEntre(idEmpresa, local.getIdUsuario(), 0, inicio, fin),
                        valor(repositorioVenta.sumarGananciaEntre(
                                idEmpresa, local.getIdUsuario(), 0, inicio, fin))))
                .toList();

        BigDecimal total = locales.stream()
                .map(VentaLocalDto::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal ganancia = locales.stream()
                .map(VentaLocalDto::ganancia)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new VentasPorLocalDto(diasValidos, total, ganancia, locales);
    }

    /**
     * Todas las ventas de los locales de la empresa en un periodo. Se puede
     * filtrar por un local concreto.
     */
    @Transactional(readOnly = true)
    public VentasEmpresaDto ventas(Integer idEmpresa, Integer dias,
                                   Integer idEmpleado) {

        int diasValidos = dias == null ? 30 : Math.max(1, Math.min(dias, 365));

        LocalDate hoy = zonaNegocio.hoy();
        OffsetDateTime inicio = zonaNegocio.inicioDelDia(hoy.minusDays(diasValidos - 1L));
        OffsetDateTime fin = zonaNegocio.inicioDelDia(hoy.plusDays(1));

        List<Usuario> empleados =
                repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa);

        if (idEmpleado != null) {
            boolean pertenece = empleados.stream()
                    .anyMatch(local -> local.getIdUsuario().equals(idEmpleado)
                            && local.getRol() != null
                            && "Empleado".equalsIgnoreCase(local.getRol().getNombre()));

            if (!pertenece) {
                throw new IllegalArgumentException(
                        "El local no pertenece a tu empresa");
            }
        }

        // Sin filtro de local se devuelven todas las ventas de la empresa,
        // incluidas las históricas que no tienen local identificado.
        int filtro = idEmpleado != null ? idEmpleado : TODAS_LAS_VENTAS;

        List<VentaEmpresaDto> ventas = repositorioVenta
                .buscarConDetalleEntre(idEmpresa, filtro, 0, inicio, fin).stream()
                .map(venta -> {
                    Usuario local = venta.getEmpleado();
                    Usuario vendedor = venta.getVendedorEfectivo();
                    return new VentaEmpresaDto(
                            venta.getIdVenta(),
                            venta.getFecha(),
                            local != null ? local.getIdUsuario() : null,
                            nombreLocal(local),
                            nombreLocal(vendedor),
                            venta.getTotal(),
                            gananciaDe(venta),
                            venta.isDevuelta(),
                            venta.getDetalles().stream()
                                    .map(VentaDetalleDto::new)
                                    .toList());
                })
                .toList();

        List<VentaEmpresaDto> validas = ventas.stream()
                .filter(venta -> !venta.devuelta())
                .toList();

        BigDecimal total = validas.stream()
                .map(VentaEmpresaDto::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal ganancia = validas.stream()
                .map(VentaEmpresaDto::ganancia)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long cantidad = validas.size();

        BigDecimal ticketPromedio = cantidad > 0
                ? total.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new VentasEmpresaDto(
                diasValidos, total, ganancia, cantidad, ticketPromedio, ventas);
    }

    /** Ganancia neta de una venta: (precio - costo) por cantidad. */
    private BigDecimal gananciaDe(com.invenplay.demo.BD.Venta venta) {
        return venta.getDetalles().stream()
                .map(detalle -> detalle.getPrecioUnitario()
                        .subtract(detalle.getCostoUnitario())
                        .multiply(detalle.getCantidad()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private LocalResumenDto resumenDeLocal(Usuario local, Integer idEmpresa,
                                           OffsetDateTime inicioPeriodo,
                                           OffsetDateTime inicioHoy,
                                           OffsetDateTime fin) {

        Integer idLocal = local.getIdUsuario();

        long productos = repositorioInventario
                .countByUsuario_IdUsuarioAndEmpleado_IdUsuario(idEmpresa, idLocal);

        BigDecimal stock = valor(repositorioInventario
                .sumarCantidadLocal(idEmpresa, idLocal));

        long stockBajo = repositorioInventario
                .countByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCantidadLessThanEqual(
                        idEmpresa, idLocal,
                        inventarioServicio.getStockBajoMinimo());

        BigDecimal ventasPeriodo = valor(repositorioVenta
                .sumarTotalEntre(idEmpresa, idLocal, 0, inicioPeriodo, fin));

        long ventasCantidad = repositorioVenta
                .contarEntre(idEmpresa, idLocal, 0, inicioPeriodo, fin);

        BigDecimal ventasHoy = valor(repositorioVenta
                .sumarTotalEntre(idEmpresa, idLocal, 0, inicioHoy, fin));

        CajaResumenDto caja = cajaServicio.obtenerResumen(idEmpresa, idLocal);

        return new LocalResumenDto(
                idLocal,
                local.getNombreEmpresa() != null
                        ? local.getNombreEmpresa()
                        : local.getCorreo(),
                local.getCorreo(),
                local.getEstado() != null ? local.getEstado().getNombre() : null,
                productos,
                stock,
                stockBajo,
                caja.fisico(),
                caja.digital(),
                ventasPeriodo,
                ventasCantidad,
                ventasHoy,
                valor(repositorioVenta.sumarGananciaEntre(
                        idEmpresa, idLocal, 0, inicioPeriodo, fin)));
    }

    /** Nombre con el que se muestra el local que realizó la venta. */
    private String nombreLocal(Usuario vendedor) {
        if (vendedor == null) {
            return null;
        }
        return vendedor.getNombreEmpresa() != null
                && !vendedor.getNombreEmpresa().isBlank()
                        ? vendedor.getNombreEmpresa()
                        : vendedor.getCorreo();
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
