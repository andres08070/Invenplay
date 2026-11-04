package com.invenplay.demo.Servicio;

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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Datos de la empresa para su propio panel. La empresa solo consulta:
 * locales (empleados), inventario de cada local y ventas por local.
 */
@Service
public class EmpresaServicio {

    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioInventario repositorioInventario;
    private final RepositorioVenta repositorioVenta;
    private final InventarioServicio inventarioServicio;

    public EmpresaServicio(RepositorioUsuario repositorioUsuario,
                           RepositorioInventario repositorioInventario,
                           RepositorioVenta repositorioVenta,
                           InventarioServicio inventarioServicio) {
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioInventario = repositorioInventario;
        this.repositorioVenta = repositorioVenta;
        this.inventarioServicio = inventarioServicio;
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
     * 30 días.
     */
    @Transactional(readOnly = true)
    public List<LocalResumenDto> listarLocales(Integer idEmpresa) {

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        OffsetDateTime inicioPeriodo = hoy.minusDays(29)
                .atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime inicioHoy = hoy.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime fin = hoy.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

        return repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa).stream()
                .map(local -> resumenDeLocal(local, idEmpresa,
                        inicioPeriodo, inicioHoy, fin))
                .toList();
    }

    /**
     * Inventario de un local. Valida que el empleado pertenezca a la empresa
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

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        OffsetDateTime inicioPeriodo = hoy.minusDays(29)
                .atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime inicioHoy = hoy.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime fin = hoy.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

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

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        OffsetDateTime inicio = hoy.minusDays(diasValidos - 1L)
                .atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime fin = hoy.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

        List<VentaLocalDto> locales = repositorioUsuario
                .findEmpleadosDeEmpresa(idEmpresa).stream()
                .map(local -> new VentaLocalDto(
                        local.getIdUsuario(),
                        local.getNombreEmpresa() != null
                                ? local.getNombreEmpresa()
                                : local.getCorreo(),
                        valor(repositorioVenta.sumarTotalEntre(
                                local.getIdUsuario(), inicio, fin)),
                        repositorioVenta
                                .countByUsuario_IdUsuarioAndFechaGreaterThanEqualAndFechaLessThan(
                                        local.getIdUsuario(), inicio, fin),
                        valor(repositorioVenta.sumarGananciaEntre(
                                local.getIdUsuario(), inicio, fin))))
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

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        OffsetDateTime inicio = hoy.minusDays(diasValidos - 1L)
                .atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime fin = hoy.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

        List<Usuario> empleados =
                repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa);

        if (idEmpleado != null) {
            boolean pertenece = empleados.stream()
                    .anyMatch(local -> local.getIdUsuario().equals(idEmpleado));

            if (!pertenece) {
                throw new IllegalArgumentException(
                        "El local no pertenece a tu empresa");
            }

            empleados = empleados.stream()
                    .filter(local -> local.getIdUsuario().equals(idEmpleado))
                    .toList();
        }

        if (empleados.isEmpty()) {
            return new VentasEmpresaDto(
                    diasValidos, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                    BigDecimal.ZERO, List.of());
        }

        Map<Integer, String> nombres = new HashMap<>();
        empleados.forEach(local -> nombres.put(
                local.getIdUsuario(),
                local.getNombreEmpresa() != null
                        ? local.getNombreEmpresa()
                        : local.getCorreo()));

        List<Integer> ids = empleados.stream()
                .map(Usuario::getIdUsuario)
                .toList();

        List<VentaEmpresaDto> ventas = repositorioVenta
                .buscarPorUsuariosEntre(ids, inicio, fin).stream()
                .map(venta -> new VentaEmpresaDto(
                        venta.getIdVenta(),
                        venta.getFecha(),
                        venta.getUsuario().getIdUsuario(),
                        nombres.get(venta.getUsuario().getIdUsuario()),
                        venta.getTotal(),
                        gananciaDe(venta),
                        venta.getDetalles().stream()
                                .map(VentaDetalleDto::new)
                                .toList()))
                .toList();

        BigDecimal total = ventas.stream()
                .map(VentaEmpresaDto::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal ganancia = ventas.stream()
                .map(VentaEmpresaDto::ganancia)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long cantidad = ventas.size();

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
                .sumarTotalEntre(idLocal, inicioPeriodo, fin));

        long ventasCantidad = repositorioVenta
                .countByUsuario_IdUsuarioAndFechaGreaterThanEqualAndFechaLessThan(
                        idLocal, inicioPeriodo, fin);

        BigDecimal ventasHoy = valor(repositorioVenta
                .sumarTotalEntre(idLocal, inicioHoy, fin));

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
                ventasPeriodo,
                ventasCantidad,
                ventasHoy,
                valor(repositorioVenta.sumarGananciaEntre(
                        idLocal, inicioPeriodo, fin)));
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
