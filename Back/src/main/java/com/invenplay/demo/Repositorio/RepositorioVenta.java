package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalle;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface RepositorioVenta extends JpaRepository<Venta, Integer> {

    /**
     * Últimas 50 ventas de una empresa con su detalle. El EntityGraph evita
     * consultas adicionales al recorrer las líneas en el historial.
     */
    @EntityGraph(attributePaths = {"detalles", "detalles.producto"})
    List<Venta> findTop50ByUsuario_IdUsuarioOrderByFechaDesc(Integer idUsuario);

    // Cantidad de ventas registradas por la empresa dentro de un rango
    long countByUsuario_IdUsuarioAndFechaGreaterThanEqualAndFechaLessThan(
            Integer idUsuario, OffsetDateTime inicio, OffsetDateTime fin);

    // Suma de ingresos de la empresa dentro de un rango
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v " +
           "WHERE v.usuario.idUsuario = :idUsuario " +
           "AND v.fecha >= :inicio AND v.fecha < :fin")
    BigDecimal sumarTotalEntre(@Param("idUsuario") Integer idUsuario,
                               @Param("inicio") OffsetDateTime inicio,
                               @Param("fin") OffsetDateTime fin);

    // Suma de todos los ingresos históricos de la empresa
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v " +
           "WHERE v.usuario.idUsuario = :idUsuario")
    BigDecimal sumarTotal(@Param("idUsuario") Integer idUsuario);

    // Total histórico de ventas registradas por la empresa
    long countByUsuario_IdUsuario(Integer idUsuario);

    // Ventas del periodo ordenadas de la más antigua a la más reciente.
    // Se usan para construir la serie diaria del reporte.
    List<Venta> findByUsuario_IdUsuarioAndFechaGreaterThanEqualAndFechaLessThanOrderByFechaAsc(
            Integer idUsuario, OffsetDateTime inicio, OffsetDateTime fin);

    // Líneas vendidas en el periodo con su producto para completar la
    // categoría cuando la copia histórica aún no la tenga.
    @Query("SELECT d FROM VentaDetalle d LEFT JOIN FETCH d.producto " +
           "WHERE d.venta.usuario.idUsuario = :idUsuario " +
           "AND d.venta.fecha >= :inicio AND d.venta.fecha < :fin")
    List<VentaDetalle> buscarDetallesEntre(@Param("idUsuario") Integer idUsuario,
                                           @Param("inicio") OffsetDateTime inicio,
                                           @Param("fin") OffsetDateTime fin);

    // Ventas de varios locales (empleados) de una empresa en un periodo.
    @EntityGraph(attributePaths = {"detalles", "usuario"})
    @Query("SELECT v FROM Venta v WHERE v.usuario.idUsuario IN :ids "
           + "AND v.fecha >= :inicio AND v.fecha < :fin "
           + "ORDER BY v.fecha DESC")
    List<Venta> buscarPorUsuariosEntre(@Param("ids") List<Integer> ids,
                                       @Param("inicio") OffsetDateTime inicio,
                                       @Param("fin") OffsetDateTime fin);

    // Ganancia neta de un local en un periodo: (precio - costo) x cantidad.
    @Query("SELECT COALESCE(SUM((d.precioUnitario - d.costoUnitario) * d.cantidad), 0) "
           + "FROM VentaDetalle d "
           + "WHERE d.venta.usuario.idUsuario = :idUsuario "
           + "AND d.venta.fecha >= :inicio AND d.venta.fecha < :fin")
    BigDecimal sumarGananciaEntre(@Param("idUsuario") Integer idUsuario,
                                  @Param("inicio") OffsetDateTime inicio,
                                  @Param("fin") OffsetDateTime fin);
}
