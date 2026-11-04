package com.invenplay.demo.Servicio;


import com.invenplay.demo.BD.ProductoInventarioDto;
import com.invenplay.demo.BD.ResumenInventarioDto;
import com.invenplay.demo.Repositorio.RepositorioAuditoria;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class InventarioServicio {

    @Autowired
    private RepositorioInventario repositorioInventario;

    @Autowired
    private RepositorioAuditoria repositorioAuditoria;

    // Productos con cantidad menor o igual a este valor se consideran "stock bajo"
    @Value("${app.inventario.stock-bajo-minimo:5}")
    private BigDecimal stockBajoMinimo;

    public BigDecimal getStockBajoMinimo() {
        return stockBajoMinimo;
    }

    public List<ProductoInventarioDto> listarPorUsuario(Integer idUsuario) {
        return repositorioInventario.findByUsuario_IdUsuarioOrderByNombreAsc(idUsuario)
                .stream()
                .map(ProductoInventarioDto::new)
                .toList();
    }

    /** Productos que pertenecen a un local (empleado) de la empresa. */
    public List<ProductoInventarioDto> listarPorLocal(Integer idEmpresa, Integer idEmpleado) {
        return repositorioInventario
                .findByUsuario_IdUsuarioAndEmpleado_IdUsuarioOrderByNombreAsc(
                        idEmpresa, idEmpleado)
                .stream()
                .map(ProductoInventarioDto::new)
                .toList();
    }

    /** Resumen del inventario de un local. */
    public ResumenInventarioDto obtenerResumenLocal(Integer idEmpresa,
                                                    Integer idEmpleado) {

        long totalProductos = repositorioInventario
                .countByUsuario_IdUsuarioAndEmpleado_IdUsuario(idEmpresa, idEmpleado);

        long stockBajo = repositorioInventario
                .countByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCantidadLessThanEqual(
                        idEmpresa, idEmpleado, stockBajoMinimo);

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        OffsetDateTime inicioDia = hoy.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime finDia = hoy.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

        long movimientosHoy = repositorioAuditoria
                .contarMovimientosEntre(idEmpleado, inicioDia, finDia);

        return new ResumenInventarioDto(totalProductos, stockBajo, movimientosHoy);
    }

    /**
     * Cuenta los productos totales, los de stock bajo y los movimientos
     * de inventario registrados hoy por el usuario.
     */
    public ResumenInventarioDto obtenerResumen(Integer idUsuario) {

        long totalProductos = repositorioInventario.countByUsuario_IdUsuario(idUsuario);

        long stockBajo = repositorioInventario
                .countByUsuario_IdUsuarioAndCantidadLessThanEqual(idUsuario, stockBajoMinimo);

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = LocalDate.now(zona);
        OffsetDateTime inicioDia = hoy.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime finDia = hoy.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

        long movimientosHoy = repositorioAuditoria
                .contarMovimientosEntre(idUsuario, inicioDia, finDia);

        return new ResumenInventarioDto(totalProductos, stockBajo, movimientosHoy);
    }
}
