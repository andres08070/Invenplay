package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalle;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Consultas de ventas.
 *
 * <p>La venta pertenece a la empresa ({@code ventas.id_usuario}) y el local
 * que la registró está en {@code ventas.id_empleado}. Las ventas históricas,
 * anteriores a esa separación, tienen {@code id_empleado} NULL y guardaron al
 * vendedor en {@code id_usuario}; por eso las consultas aceptan las dos
 * formas y nunca mezclan empresas.</p>
 *
 * <p>El parámetro {@code idEmpleado} usa {@code 0} para indicar "todas las
 * ventas de la empresa"; cualquier otro valor limita el resultado a ese
 * local, incluidas sus ventas históricas.</p>
 */
@Repository
public interface RepositorioVenta extends JpaRepository<Venta, Integer> {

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
     * Últimas ventas de la empresa (o de un local), con su detalle, para el
     * historial del panel.
     */
    @EntityGraph(attributePaths = {"detalles", "detalles.producto"})
    @Query("SELECT v FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "ORDER BY v.fecha DESC")
    List<Venta> buscarRecientes(@Param("idEmpresa") Integer idEmpresa,
                                @Param("idEmpleado") int idEmpleado,
                                Pageable pagina);

    /**
     * Ventas de la empresa (o de un local) en un periodo, de la más antigua
     * a la más reciente. Se usa para el reporte y la serie diaria.
     */
    @Query("SELECT v FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin "
            + "ORDER BY v.fecha ASC")
    List<Venta> buscarEntre(@Param("idEmpresa") Integer idEmpresa,
                            @Param("idEmpleado") int idEmpleado,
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
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin "
            + "ORDER BY v.fecha DESC")
    List<Venta> buscarConDetalleEntre(@Param("idEmpresa") Integer idEmpresa,
                                      @Param("idEmpleado") int idEmpleado,
                                      @Param("inicio") OffsetDateTime inicio,
                                      @Param("fin") OffsetDateTime fin);

    /** Cantidad de ventas de la empresa (o de un local) en el periodo. */
    @Query("SELECT COUNT(v) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    long contarEntre(@Param("idEmpresa") Integer idEmpresa,
                     @Param("idEmpleado") int idEmpleado,
                     @Param("inicio") OffsetDateTime inicio,
                     @Param("fin") OffsetDateTime fin);

    /** Suma de ingresos de la empresa (o de un local) en el periodo. */
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    BigDecimal sumarTotalEntre(@Param("idEmpresa") Integer idEmpresa,
                               @Param("idEmpleado") int idEmpleado,
                               @Param("inicio") OffsetDateTime inicio,
                               @Param("fin") OffsetDateTime fin);

    /** Cantidad histórica de ventas de la empresa (o de un local). */
    @Query("SELECT COUNT(v) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL)
    long contarTotal(@Param("idEmpresa") Integer idEmpresa,
                     @Param("idEmpleado") int idEmpleado);

    /** Ingresos históricos de la empresa (o de un local). */
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL)
    BigDecimal sumarTotal(@Param("idEmpresa") Integer idEmpresa,
                          @Param("idEmpleado") int idEmpleado);

    /**
     * Líneas vendidas en el periodo con su producto, para completar la
     * categoría cuando la copia histórica aún no la tenga.
     */
    @Query("SELECT d FROM VentaDetalle d "
            + "JOIN d.venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "LEFT JOIN FETCH d.producto "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    List<VentaDetalle> buscarDetallesEntre(@Param("idEmpresa") Integer idEmpresa,
                                           @Param("idEmpleado") int idEmpleado,
                                           @Param("inicio") OffsetDateTime inicio,
                                           @Param("fin") OffsetDateTime fin);

    /** Ganancia neta de la empresa (o de un local) en el periodo. */
    @Query("SELECT COALESCE(SUM((d.precioUnitario - d.costoUnitario) * d.cantidad), 0) "
            + "FROM VentaDetalle d "
            + "JOIN d.venta v "
            + "LEFT JOIN v.usuario u "
            + "LEFT JOIN u.empresa e "
            + "LEFT JOIN v.empleado emp "
            + "WHERE " + DE_LA_EMPRESA + " AND " + DEL_LOCAL + " "
            + "AND v.fecha >= :inicio AND v.fecha < :fin")
    BigDecimal sumarGananciaEntre(@Param("idEmpresa") Integer idEmpresa,
                                  @Param("idEmpleado") int idEmpleado,
                                  @Param("inicio") OffsetDateTime inicio,
                                  @Param("fin") OffsetDateTime fin);
}
