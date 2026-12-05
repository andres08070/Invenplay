package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CajaSesionDto;
import com.invenplay.demo.BD.CategoriaVentaDto;
import com.invenplay.demo.BD.FiadoDto;
import com.invenplay.demo.BD.FiadoResumenDto;
import com.invenplay.demo.BD.FiadosDto;
import com.invenplay.demo.BD.ProductoVendidoDto;
import com.invenplay.demo.BD.ReporteVentasDto;
import com.invenplay.demo.BD.ResumenReporteDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.VentaDiaDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Convierte los reportes de ventas, fiados y cierres en hojas de Excel.
 *
 * <p>La primera hoja de cada archivo es el detalle completo, con el mismo
 * contenido del PDF. El resumen va en una hoja aparte para no mezclarlo con
 * la descripción principal.</p>
 */
@Service
public class ReporteExcelServicio {

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ExcelServicio excelServicio;

    public ReporteExcelServicio(ExcelServicio excelServicio) {
        this.excelServicio = excelServicio;
    }

    public byte[] ventas(ReporteVentasDto reporte, Usuario empresa) {
        ResumenReporteDto r = reporte.getResumen();
        List<String> meta = metadatos(empresa,
                "Periodo: " + (r != null ? r.getDias() : 30) + " días");

        List<List<Object>> resumen = new ArrayList<>();
        resumen.add(fila("Empresa", nombre(empresa)));
        resumen.add(fila("NIT", empresa != null ? empresa.getNit() : null));
        resumen.add(fila("Periodo", r != null ? r.getDias() + " días" : null));
        resumen.add(fila("Ventas del periodo", r != null ? r.getVentasPeriodo() : 0));
        resumen.add(fila("Ingresos del periodo", r != null ? r.getIngresosPeriodo() : BigDecimal.ZERO));
        resumen.add(fila("Costos del periodo", r != null ? r.getCostosPeriodo() : BigDecimal.ZERO));
        resumen.add(fila("Ganancia neta", r != null ? r.getGananciaNeta() : BigDecimal.ZERO));
        resumen.add(fila("Margen de ganancia", r != null ? r.getMargenGanancia() : BigDecimal.ZERO));
        resumen.add(fila("Unidades vendidas", r != null ? r.getUnidadesPeriodo() : BigDecimal.ZERO));
        resumen.add(fila("Ventas de hoy", r != null ? r.getVentasHoy() : 0));
        resumen.add(fila("Ingresos de hoy", r != null ? r.getIngresosHoy() : BigDecimal.ZERO));
        resumen.add(fila("Ventas históricas", r != null ? r.getVentasTotales() : 0));
        resumen.add(fila("Ingresos históricos", r != null ? r.getIngresosTotales() : BigDecimal.ZERO));

        List<List<Object>> dias = new ArrayList<>();
        if (reporte.getSerieDiaria() != null) {
            for (VentaDiaDto dia : reporte.getSerieDiaria()) {
                dias.add(List.of(
                        fecha(dia.getFecha()),
                        dia.getVentas(),
                        numero(dia.getIngresos())));
            }
        }

        List<List<Object>> productos = new ArrayList<>();
        if (reporte.getProductos() != null) {
            for (ProductoVendidoDto producto : reporte.getProductos()) {
                productos.add(List.of(
                        texto(producto.getNombre()),
                        texto(producto.getCategoria()),
                        numero(producto.getCantidad()),
                        numero(producto.getIngresos())));
            }
        }

        List<List<Object>> categorias = new ArrayList<>();
        if (reporte.getCategorias() != null) {
            for (CategoriaVentaDto categoria : reporte.getCategorias()) {
                categorias.add(List.of(
                        texto(categoria.getCategoria()),
                        numero(categoria.getCantidad()),
                        numero(categoria.getIngresos())));
            }
        }

        return excelServicio.generar(List.of(
                new ExcelServicio.Hoja("Ventas por día",
                        "Ventas por día", meta,
                        List.of("Fecha", "Ventas", "Ingresos"), dias,
                        new int[]{16, 12, 18}, new int[]{3}),
                new ExcelServicio.Hoja("Productos",
                        "Productos más vendidos", meta,
                        List.of("Producto", "Categoría", "Cantidad", "Ingresos"),
                        productos, new int[]{40, 24, 14, 18}, new int[]{4}),
                new ExcelServicio.Hoja("Categorías",
                        "Ventas por categoría", meta,
                        List.of("Categoría", "Cantidad", "Ingresos"),
                        categorias, new int[]{30, 14, 18}, new int[]{3}),
                new ExcelServicio.Hoja("Resumen",
                        "Resumen del reporte", meta,
                        List.of("Indicador", "Valor"), resumen,
                        new int[]{30, 48}, new int[0])
        ));
    }

    public byte[] fiados(FiadosDto datos, Usuario empresa) {
        FiadoResumenDto r = datos.resumen();
        List<String> meta = metadatos(empresa, null);

        List<List<Object>> resumen = new ArrayList<>();
        resumen.add(fila("Empresa", nombre(empresa)));
        resumen.add(fila("NIT", empresa != null ? empresa.getNit() : null));
        resumen.add(fila("Créditos pendientes", r != null ? r.pendientes() : 0));
        resumen.add(fila("Dinero por cobrar", r != null ? r.montoPendiente() : BigDecimal.ZERO));
        resumen.add(fila("Créditos pagados", r != null ? r.pagados() : 0));
        resumen.add(fila("Total cobrado", r != null ? r.montoPagado() : BigDecimal.ZERO));

        List<List<Object>> filas = new ArrayList<>();
        for (FiadoDto fiado : datos.fiados()) {
            filas.add(List.of(
                    fecha(fiado.fecha()),
                    texto(fiado.deudorNombre()),
                    texto(fiado.deudorDocumento()),
                    texto(fiado.deudorTelefono()),
                    texto(fiado.local()),
                    texto(fiado.vendedor()),
                    fecha(fiado.fechaVencimiento()),
                    numero(fiado.monto()),
                    numero(fiado.montoPagado()),
                    numero(fiado.saldo()),
                    estado(fiado),
                    texto(fiado.nota())));
        }

        List<String> cabeceras = List.of(
                "Fecha", "Cliente", "Documento", "Teléfono", "Local",
                "Vendedor", "Vence", "Monto", "Abonado", "Saldo",
                "Estado", "Nota");

        return excelServicio.generar(List.of(
                new ExcelServicio.Hoja("Créditos",
                        "Reporte de créditos", meta, cabeceras, filas,
                        new int[]{14, 28, 18, 18, 24, 24, 14, 14, 14, 14, 14, 42},
                        new int[]{8, 9, 10}),
                new ExcelServicio.Hoja("Resumen",
                        "Resumen de créditos", meta,
                        List.of("Indicador", "Valor"), resumen,
                        new int[]{30, 48}, new int[0])
        ));
    }

    public byte[] cierres(List<CajaSesionDto> cierres, Usuario empresa,
                          LocalDate desde, LocalDate hasta) {
        BigDecimal faltante = BigDecimal.ZERO;
        BigDecimal sobrante = BigDecimal.ZERO;
        BigDecimal neto = BigDecimal.ZERO;

        List<String> meta = metadatos(empresa,
                "Desde: " + fecha(desde) + " · Hasta: " + fecha(hasta));

        List<List<Object>> filas = new ArrayList<>();

        for (CajaSesionDto cierre : cierres) {
            BigDecimal difFisico = numero(cierre.diferenciaFisico());
            BigDecimal difDigital = numero(cierre.diferenciaDigital());

            if (difFisico.compareTo(BigDecimal.ZERO) < 0) {
                faltante = faltante.add(difFisico.abs());
            }
            if (difFisico.compareTo(BigDecimal.ZERO) > 0) {
                sobrante = sobrante.add(difFisico);
            }
            neto = neto.add(difFisico).add(difDigital);

            filas.add(List.of(
                    fecha(cierre.fechaCierre()),
                    texto(cierre.local()),
                    hora(cierre.fechaApertura()),
                    hora(cierre.fechaCierre()),
                    numero(cierre.esperadoFisico()),
                    numero(cierre.contadoFisico()),
                    numero(cierre.diferenciaFisico()),
                    numero(cierre.esperadoDigital()),
                    numero(cierre.contadoDigital()),
                    numero(cierre.diferenciaDigital()),
                    texto(cierre.notas())));
        }

        List<List<Object>> resumen = new ArrayList<>();
        resumen.add(fila("Empresa", nombre(empresa)));
        resumen.add(fila("NIT", empresa != null ? empresa.getNit() : null));
        resumen.add(fila("Desde", fecha(desde)));
        resumen.add(fila("Hasta", fecha(hasta)));
        resumen.add(fila("Cierres", cierres.size()));
        resumen.add(fila("Faltante físico", faltante));
        resumen.add(fila("Sobrante físico", sobrante));
        resumen.add(fila("Diferencia neta", neto));

        List<String> cabeceras = List.of(
                "Fecha", "Local", "Apertura", "Cierre",
                "Esperado físico", "Contado físico", "Diferencia físico",
                "Esperado digital", "Contado digital", "Diferencia digital",
                "Notas");

        return excelServicio.generar(List.of(
                new ExcelServicio.Hoja("Cierres",
                        "Reporte de cierres de caja", meta, cabeceras, filas,
                        new int[]{14, 26, 12, 12, 18, 18, 18, 18, 18, 18, 42},
                        new int[]{5, 6, 7, 8, 9, 10}),
                new ExcelServicio.Hoja("Resumen",
                        "Resumen de cierres", meta,
                        List.of("Indicador", "Valor"), resumen,
                        new int[]{30, 48}, new int[0])
        ));
    }

    public byte[] diario(ReporteVentasDto reporte, Usuario empresa,
                         LocalDate fecha) {
        ResumenReporteDto r = reporte.getResumen();
        List<String> meta = metadatos(empresa, "Fecha: " + fecha(fecha));

        long ventas = r != null ? r.getVentasPeriodo() : 0;
        BigDecimal ingresos = r != null && r.getIngresosPeriodo() != null
                ? r.getIngresosPeriodo()
                : BigDecimal.ZERO;
        BigDecimal ticket = ventas > 0
                ? ingresos.divide(BigDecimal.valueOf(ventas), 2,
                        java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<List<Object>> resumen = new ArrayList<>();
        resumen.add(fila("Fecha", fecha(fecha)));
        resumen.add(fila("Ventas del día", ventas));
        resumen.add(fila("Ingresos del día", ingresos));
        resumen.add(fila("Costos del día", r != null ? r.getCostosPeriodo() : BigDecimal.ZERO));
        resumen.add(fila("Ganancia neta", r != null ? r.getGananciaNeta() : BigDecimal.ZERO));
        resumen.add(fila("Margen de ganancia", r != null ? r.getMargenGanancia() : BigDecimal.ZERO));
        resumen.add(fila("Unidades vendidas", r != null ? r.getUnidadesPeriodo() : BigDecimal.ZERO));
        resumen.add(fila("Ticket promedio", ticket));
        resumen.add(fila("Ventas históricas", r != null ? r.getVentasTotales() : 0));
        resumen.add(fila("Ingresos históricos", r != null ? r.getIngresosTotales() : BigDecimal.ZERO));

        List<List<Object>> productos = new ArrayList<>();
        if (reporte.getProductos() != null) {
            for (ProductoVendidoDto producto : reporte.getProductos()) {
                productos.add(List.of(
                        texto(producto.getNombre()),
                        texto(producto.getCategoria()),
                        numero(producto.getCantidad()),
                        numero(producto.getIngresos())));
            }
        }

        List<List<Object>> categorias = new ArrayList<>();
        if (reporte.getCategorias() != null) {
            for (CategoriaVentaDto categoria : reporte.getCategorias()) {
                categorias.add(List.of(
                        texto(categoria.getCategoria()),
                        numero(categoria.getCantidad()),
                        numero(categoria.getIngresos())));
            }
        }

        return excelServicio.generar(List.of(
                new ExcelServicio.Hoja("Productos",
                        "Productos vendidos del día", meta,
                        List.of("Producto", "Categoría", "Cantidad", "Ingresos"),
                        productos, new int[]{40, 24, 14, 18}, new int[]{4}),
                new ExcelServicio.Hoja("Categorías",
                        "Ventas por categoría del día", meta,
                        List.of("Categoría", "Cantidad", "Ingresos"),
                        categorias, new int[]{30, 14, 18}, new int[]{3}),
                new ExcelServicio.Hoja("Resumen",
                        "Resumen del día", meta,
                        List.of("Indicador", "Valor"), resumen,
                        new int[]{30, 22}, new int[0])
        ));
    }

    private List<String> metadatos(Usuario empresa, String extra) {
        List<String> meta = new ArrayList<>();
        meta.add("Empresa: " + nombre(empresa));
        meta.add("NIT: " + (empresa != null && empresa.getNit() != null
                ? empresa.getNit()
                : "—"));

        if (extra != null && !extra.isBlank()) {
            meta.add(extra);
        }

        meta.add("Generado: " + FECHA_HORA.format(
                OffsetDateTime.now()));
        return meta;
    }

    private List<Object> fila(String etiqueta, Object valor) {
        List<Object> fila = new ArrayList<>();
        fila.add(etiqueta);
        fila.add(valor);
        return fila;
    }

    private String nombre(Usuario empresa) {
        if (empresa == null) {
            return "InvenPlay";
        }
        return texto(empresa.getNombreEmpresa());
    }

    private String fecha(OffsetDateTime valor) {
        return valor == null ? "" : FECHA.format(valor.toLocalDate());
    }

    private String fecha(LocalDate valor) {
        return valor == null ? "" : FECHA.format(valor);
    }

    private String hora(OffsetDateTime valor) {
        return valor == null ? "" : HORA.format(valor.toLocalTime());
    }

    private String estado(FiadoDto fiado) {
        if ("PAGADO".equalsIgnoreCase(fiado.estado())) {
            return "Pagado";
        }
        return fiado.montoPagado() != null
                && fiado.montoPagado().compareTo(BigDecimal.ZERO) > 0
                        ? "Abonando"
                        : "Pendiente";
    }

    private String texto(String valor) {
        return valor != null && !valor.isBlank() ? valor : "—";
    }

    private BigDecimal numero(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }
}
