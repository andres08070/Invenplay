package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalle;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Consultas de ventas.
 *
 * <p>La venta pertenece a la empresa ({@code ventas.id_usuario}) y el local
 * dueño del inventario está en {@code ventas.id_empleado}. La cuenta que
 * registró la venta (el empleado o uno de sus vendedores) está en
 * {@code ventas.id_vendedor}. Las ventas históricas, anteriores a esa
 * separación, tienen ambos campos NULL y guardaron al vendedor en
 * {@code id_usuario}; por eso las consultas aceptan las dos formas y nunca
 * mezclan empresas.</p>
 *
 * <p>Los parámetros {@code idEmpleado} y {@code idVendedor} usan {@code 0}
 * para indicar "sin filtro". El local suma las ventas del empleado y las de
 * sus vendedores; el vendedor solo ve las suyas.</p>
 */
@Repository
public interface RepositorioVenta extends JpaRepository<Venta, Integer> {

    /**
     * Borra las ventas de una cuenta antes de eliminarla: las que tiene como
     * empresa dueña, como local o como vendedor. La base borra en cascada el
     * detalle, los fiados y las devoluciones, y deja sin venta los
     * movimientos de caja.
     */
    @Modifying
    @Query(value = "DELETE FROM ventas "
            + "WHERE id_usuario = :id OR id_empleado = :id OR id_vendedor = :id",
            nativeQuery = true)
    int eliminarDeCuenta(@Param("id") Integer id);

    /**
     * La venta es de la empresa indicada: porque la empresa es la dueña o
     * porque el vendedor pertenece a ella (ventas antiguas).
     */
    String DE_LA_EMPRESA =
            "(u.idUsuario = :idEmpresa OR e.idUsuario = :idEmpresa)";

    /**
     * Todas las ventas de la empresa o solo las de un local concreto,
     * contando también las históricas guardadas sin {@code id_empleado}.
     */
    String DEL_LOCAL =
            "(:idEmpleado = 0"
            + " OR emp.idUsuario = :idEmpleado"
            + " OR (emp.idUsuario IS NULL AND u.idUsuario = :idEmpleado))";

    /**
     * Limita a las ventas registradas por una cuenta concreta. Se usa para
     * que un vendedor vea únicamente sus propias ventas, mientras el local
     * (empleado) sigue viendo las de todos sus vendedores.
     */
    String DEL_VENDEDOR =
            "(:idVendedor = 0 OR vend.idUsuario = :idVendedor)";

    /**
     * Últimas ventas de la empresa (o de un local), con su detalle, para el
     * historial del panel.
     */
    @EntityGraph(attributePaths = {
            "detalles", "detalles.producto", "empleado", "vendedor",
            "usuario", "usuario.empresa", "devolucion"})
    @Query("SELECT v FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "ORDER BY v.fecha DESC")
    List<Venta> buscarRecientes(@Param("idEmpresa") Integer idEmpresa,
                                @Param("idEmpleado") int idEmpleado,
                                @Param("idVendedor") int idVendedor,
                                Pageable pagina);

    /**
     * Una venta concreta con su detalle, local y vendedor, respetando el
     * alcance de la sesión (empresa, local o vendedor).
     */
    @EntityGraph(attributePaths = {
            "detalles", "detalles.producto", "empleado", "vendedor",
            "usuario", "usuario.empresa", "devolucion"})
    @Query("SELECT v FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE v.idVenta = :idVenta AND "
            + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR)
    Optional<Venta> buscarParaRecibo(@Param("idVenta") Integer idVenta,
                                     @Param("idEmpresa") Integer idEmpresa,
                                     @Param("idEmpleado") int idEmpleado,
                                     @Param("idVendedor") int idVendedor);

    /**
     * Ventas de la empresa (o de un local) en un periodo, de la más antigua
     * a la más reciente. Se usa para el reporte y la serie diaria.
     */
    @Query("SELECT v FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "AND v.devuelta = false "
            + "AND v.fecha >= :inicio AND v.fecha < :fin "
            + "ORDER BY v.fecha ASC")
    List<Venta> buscarEntre(@Param("idEmpresa") Integer idEmpresa,
                            @Param("idEmpleado") int idEmpleado,
                            @Param("idVendedor") int idVendedor,
                            @Param("inicio") OffsetDateTime inicio,
                            @Param("fin") OffsetDateTime fin);

    /**
     * Ventas del periodo con su detalle y el local que vendió, para la
     * pestaña de ventas del panel de empresa.
     */
    @EntityGraph(attributePaths = {"detalles", "detalles.producto"})
    @Query("SELECT v FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin "
            + "ORDER BY v.fecha DESC")
    List<Venta> buscarConDetalleEntre(@Param("idEmpresa") Integer idEmpresa,
                                      @Param("idEmpleado") int idEmpleado,
                                      @Param("idVendedor") int idVendedor,
                                      @Param("inicio") OffsetDateTime inicio,
                                      @Param("fin") OffsetDateTime fin);

    /** Cantidad de ventas de la empresa (o de un local) en el periodo. */
    @Query("SELECT COUNT(v) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "AND v.devuelta = false "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    long contarEntre(@Param("idEmpresa") Integer idEmpresa,
                     @Param("idEmpleado") int idEmpleado,
                     @Param("idVendedor") int idVendedor,
                     @Param("inicio") OffsetDateTime inicio,
                     @Param("fin") OffsetDateTime fin);

    /** Suma de ingresos de la empresa (o de un local) en el periodo. */
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "AND v.devuelta = false "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    BigDecimal sumarTotalEntre(@Param("idEmpresa") Integer idEmpresa,
                               @Param("idEmpleado") int idEmpleado,
                               @Param("idVendedor") int idVendedor,
                               @Param("inicio") OffsetDateTime inicio,
                               @Param("fin") OffsetDateTime fin);

    /** Cantidad histórica de ventas de la empresa (o de un local). */
    @Query("SELECT COUNT(v) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR
            + " AND v.devuelta = false")
    long contarTotal(@Param("idEmpresa") Integer idEmpresa,
                     @Param("idEmpleado") int idEmpleado,
                     @Param("idVendedor") int idVendedor);

    /** Ingresos históricos de la empresa (o de un local). */
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR
            + " AND v.devuelta = false")
    BigDecimal sumarTotal(@Param("idEmpresa") Integer idEmpresa,
                          @Param("idEmpleado") int idEmpleado,
                          @Param("idVendedor") int idVendedor);

    /**
     * Líneas vendidas en el periodo con su producto, para completar la
     * categoría cuando la copia histórica aún no la tenga.
     */
    @Query("SELECT d FROM VentaDetalle d "
            + "JOIN d.venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "LEFT JOIN FETCH d.producto "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "AND v.devuelta = false "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    List<VentaDetalle> buscarDetallesEntre(@Param("idEmpresa") Integer idEmpresa,
                                           @Param("idEmpleado") int idEmpleado,
                                           @Param("idVendedor") int idVendedor,
                                           @Param("inicio") OffsetDateTime inicio,
                                           @Param("fin") OffsetDateTime fin);

    /** Ganancia neta de la empresa (o de un local) en el periodo. */
    @Query("SELECT COALESCE(SUM((d.precioUnitario - d.costoUnitario) * d.cantidad), 0) "
            + "FROM VentaDetalle d "
            + "JOIN d.venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN v.vendedor vend "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " AND " + DEL_VENDEDOR + " "
            + "AND v.devuelta = false "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    BigDecimal sumarGananciaEntre(@Param("idEmpresa") Integer idEmpresa,
                                  @Param("idEmpleado") int idEmpleado,
                                  @Param("idVendedor") int idVendedor,
                                  @Param("inicio") OffsetDateTime inicio,
                                  @Param("fin") OffsetDateTime fin);
}
