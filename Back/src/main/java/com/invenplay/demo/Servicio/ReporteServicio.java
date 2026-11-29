package com.invenplay.demo.Servicio;


import com.invenplay.demo.BD.CategoriaVentaDto;
import com.invenplay.demo.BD.ProductoVendidoDto;
import com.invenplay.demo.BD.ReporteVentasDto;
import com.invenplay.demo.BD.ResumenReporteDto;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalle;
import com.invenplay.demo.BD.VentaDiaDto;
import com.invenplay.demo.Repositorio.RepositorioVenta;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReporteServicio {

    private static final int DIAS_POR_DEFECTO = 30;
    private static final int DIAS_MAXIMOS = 365;
    private static final int MAX_PRODUCTOS = 8;
    private static final int MAX_CATEGORIAS = 6;
    private static final String SIN_CATEGORIA = "Sin categoría";

    /** Valor de {@code idEmpleado} que significa "todas las ventas". */
    private static final int TODAS_LAS_VENTAS = 0;

    @Autowired
    private RepositorioVenta repositorioVenta;

    /** Zona del negocio: el día cambia a las 00:00 de Colombia, no en la del servidor. */
    @Autowired
    private ZonaHoraria zonaNegocio;

    /**
     * Construye el reporte de ventas de los últimos días indicados.
     * Los días sin ventas se devuelven en cero para que la gráfica
     * mantenga una línea de tiempo continua.
     *
     * @param idEmpresa empresa dueña de las ventas (siempre de la sesión)
     * @param idLocal   local concreto, o {@code null} para toda la empresa
     */
    @Transactional(readOnly = true)
    public ReporteVentasDto generar(Integer idEmpresa, Integer idLocal, Integer diasSolicitados) {
        return generar(idEmpresa, idLocal, null, diasSolicitados);
    }

    /**
     * Reporte acotado a un local o a un vendedor concreto. El local incluye
     * las ventas de todos sus vendedores; el vendedor solo las suyas.
     */
    @Transactional(readOnly = true)
    public ReporteVentasDto generar(Integer idEmpresa, Integer idLocal,
                                    Integer idVendedor, Integer diasSolicitados) {

        int dias = normalizarDias(diasSolicitados);
        LocalDate hoy = zonaNegocio.hoy();
        LocalDate primerDia = hoy.minusDays(dias - 1L);

        return generarRango(idEmpresa, idLocal, idVendedor,
                primerDia, hoy, dias);
    }

    /**
     * Reporte de un solo día, para el reporte diario. La fecha no puede ser
     * futura y se interpreta en la zona del negocio.
     */
    @Transactional(readOnly = true)
    public ReporteVentasDto generarDia(Integer idEmpresa, Integer idLocal,
                                       Integer idVendedor, LocalDate fecha) {

        LocalDate dia = fecha != null ? fecha : zonaNegocio.hoy();

        if (dia.isAfter(zonaNegocio.hoy())) {
            throw new IllegalArgumentException(
                    "La fecha del reporte no puede ser futura");
        }

        return generarRango(idEmpresa, idLocal, idVendedor,
                dia, dia, 1);
    }

    private ReporteVentasDto generarRango(Integer idEmpresa, Integer idLocal,
                                          Integer idVendedor,
                                          LocalDate primerDia,
                                          LocalDate ultimoDia,
                                          int dias) {

        int local = idLocal != null ? idLocal : TODAS_LAS_VENTAS;
        int vendedor = idVendedor != null ? idVendedor : TODAS_LAS_VENTAS;

        ZoneId zona = zonaNegocio.zona();

        OffsetDateTime inicio = zonaNegocio.inicioDelDia(primerDia);
        OffsetDateTime fin = zonaNegocio.inicioDelDia(ultimoDia.plusDays(1));

        List<Venta> ventas = repositorioVenta
                .buscarEntre(idEmpresa, local, vendedor, inicio, fin);

        // Serie diaria completa, incluidos los días sin movimiento.
        Map<LocalDate, VentaDiaDto> porDia = new LinkedHashMap<>();
        for (LocalDate dia = primerDia; !dia.isAfter(ultimoDia); dia = dia.plusDays(1)) {
            porDia.put(dia, new VentaDiaDto(dia, 0, BigDecimal.ZERO));
        }

        BigDecimal ingresosPeriodo = BigDecimal.ZERO;

        for (Venta venta : ventas) {
            BigDecimal total = venta.getTotal() != null
                    ? venta.getTotal()
                    : BigDecimal.ZERO;

            ingresosPeriodo = ingresosPeriodo.add(total);

            if (venta.getFecha() == null) {
                continue;
            }

            LocalDate diaVenta = venta.getFecha()
                    .atZoneSameInstant(zona)
                    .toLocalDate();

            VentaDiaDto dia = porDia.get(diaVenta);
            if (dia != null) {
                dia.setVentas(dia.getVentas() + 1);
                dia.setIngresos(dia.getIngresos().add(total));
            }
        }

        List<VentaDetalle> detalles = repositorioVenta
                .buscarDetallesEntre(idEmpresa, local, vendedor, inicio, fin);

        BigDecimal unidadesPeriodo = BigDecimal.ZERO;
        BigDecimal costoPeriodo = BigDecimal.ZERO;
        Map<String, ProductoVendidoDto> porProducto = new LinkedHashMap<>();
        Map<String, CategoriaVentaDto> porCategoria = new LinkedHashMap<>();

        for (VentaDetalle detalle : detalles) {
            BigDecimal cantidad = detalle.getCantidad() != null
                    ? detalle.getCantidad()
                    : BigDecimal.ZERO;
            BigDecimal subtotal = detalle.getSubtotal() != null
                    ? detalle.getSubtotal()
                    : BigDecimal.ZERO;
            BigDecimal costoUnitario = detalle.getCostoUnitario() != null
                    ? detalle.getCostoUnitario()
                    : BigDecimal.ZERO;

            unidadesPeriodo = unidadesPeriodo.add(cantidad);
            costoPeriodo = costoPeriodo.add(costoUnitario.multiply(cantidad));

            String nombre = detalle.getNombre() != null
                    ? detalle.getNombre()
                    : "Producto sin nombre";
            String categoria = resolverCategoria(detalle);

            ProductoVendidoDto producto = porProducto.get(nombre);
            if (producto == null) {
                producto = new ProductoVendidoDto(nombre, categoria,
                        BigDecimal.ZERO, BigDecimal.ZERO);
                porProducto.put(nombre, producto);
            }
            producto.setCantidad(producto.getCantidad().add(cantidad));
            producto.setIngresos(producto.getIngresos().add(subtotal));

            CategoriaVentaDto grupo = porCategoria.get(categoria);
            if (grupo == null) {
                grupo = new CategoriaVentaDto(categoria,
                        BigDecimal.ZERO, BigDecimal.ZERO);
                porCategoria.put(categoria, grupo);
            }
            grupo.setIngresos(grupo.getIngresos().add(subtotal));
            grupo.setCantidad(grupo.getCantidad().add(cantidad));
        }

        List<ProductoVendidoDto> productos = new ArrayList<>(porProducto.values());
        productos.sort(Comparator
                .comparing(ProductoVendidoDto::getIngresos,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ProductoVendidoDto::getCantidad,
                        Comparator.nullsLast(Comparator.reverseOrder())));

        if (productos.size() > MAX_PRODUCTOS) {
            productos = new ArrayList<>(productos.subList(0, MAX_PRODUCTOS));
        }

        List<CategoriaVentaDto> categorias = new ArrayList<>(porCategoria.values());
        categorias.sort(Comparator.comparing(CategoriaVentaDto::getIngresos,
                Comparator.nullsLast(Comparator.reverseOrder())));
        categorias = agruparCategorias(categorias);

        VentaDiaDto diaHoy = porDia.get(ultimoDia);

        BigDecimal ingresosRedondeados = ingresosPeriodo.setScale(2, RoundingMode.HALF_UP);
        BigDecimal costosRedondeados = costoPeriodo.setScale(2, RoundingMode.HALF_UP);
        BigDecimal gananciaNeta = ingresosRedondeados.subtract(costosRedondeados);

        ResumenReporteDto resumen = new ResumenReporteDto();
        resumen.setDias(dias);
        resumen.setVentasPeriodo(ventas.size());
        resumen.setIngresosPeriodo(ingresosRedondeados);
        resumen.setCostosPeriodo(costosRedondeados);
        resumen.setGananciaNeta(gananciaNeta);
        resumen.setMargenGanancia(calcularMargen(gananciaNeta, ingresosRedondeados));
        resumen.setUnidadesPeriodo(unidadesPeriodo);
        resumen.setVentasHoy(diaHoy != null ? diaHoy.getVentas() : 0);
        resumen.setIngresosHoy(diaHoy != null
                ? diaHoy.getIngresos().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        resumen.setVentasTotales(
                repositorioVenta.contarTotal(idEmpresa, local, vendedor));
        resumen.setIngresosTotales(
                repositorioVenta.sumarTotal(idEmpresa, local, vendedor)
                        .setScale(2, RoundingMode.HALF_UP));

        return new ReporteVentasDto(
                resumen,
                new ArrayList<>(porDia.values()),
                productos,
                categorias);
    }

    private int normalizarDias(Integer dias) {
        if (dias == null) {
            return DIAS_POR_DEFECTO;
        }
        if (dias < 1) {
            throw new IllegalArgumentException("El periodo debe ser de al menos un día");
        }
        return Math.min(dias, DIAS_MAXIMOS);
    }

    private BigDecimal calcularMargen(BigDecimal ganancia, BigDecimal ingresos) {
        if (ingresos == null || ingresos.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return ganancia.multiply(BigDecimal.valueOf(100))
                .divide(ingresos, 1, RoundingMode.HALF_UP);
    }

    private String resolverCategoria(VentaDetalle detalle) {
        if (detalle.getCategoria() != null && !detalle.getCategoria().isBlank()) {
            return detalle.getCategoria();
        }
        if (detalle.getProducto() != null) {
            String categoria = detalle.getProducto().getCategoria();
            if (categoria != null && !categoria.isBlank()) {
                return categoria;
            }
        }
        return SIN_CATEGORIA;
    }

    /**
     * Deja las categorías con más ingresos y agrupa el resto en "Otras"
     * para que la gráfica de distribución siga siendo legible.
     */
    private List<CategoriaVentaDto> agruparCategorias(List<CategoriaVentaDto> categorias) {
        if (categorias.size() <= MAX_CATEGORIAS) {
            return categorias;
        }

        List<CategoriaVentaDto> principales =
                new ArrayList<>(categorias.subList(0, MAX_CATEGORIAS - 1));

        BigDecimal ingresosOtras = BigDecimal.ZERO;
        BigDecimal cantidadOtras = BigDecimal.ZERO;

        for (CategoriaVentaDto categoria : categorias.subList(MAX_CATEGORIAS - 1,
                categorias.size())) {
            ingresosOtras = ingresosOtras.add(categoria.getIngresos());
            cantidadOtras = cantidadOtras.add(categoria.getCantidad());
        }

        principales.add(new CategoriaVentaDto("Otras", ingresosOtras, cantidadOtras));
        return principales;
    }
}
