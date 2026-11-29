package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.CajaMovimiento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface RepositorioCajaMovimiento
        extends JpaRepository<CajaMovimiento, Integer> {

    /** Saldo de un medio (FISICO o DIGITAL) sumando montos con signo. */
    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM CajaMovimiento m "
            + "WHERE m.usuario.idUsuario = :idEmpresa "
            + "AND m.empleado.idUsuario = :idEmpleado "
            + "AND m.medio = :medio")
    BigDecimal sumarPorMedio(@Param("idEmpresa") Integer idEmpresa,
                             @Param("idEmpleado") Integer idEmpleado,
                             @Param("medio") String medio);

    /** Movimientos recientes de la caja del local. */
    @EntityGraph(attributePaths = {"venta"})
    @Query("SELECT m FROM CajaMovimiento m "
            + "WHERE m.usuario.idUsuario = :idEmpresa "
            + "AND m.empleado.idUsuario = :idEmpleado "
            + "ORDER BY m.fecha DESC, m.idMovimiento DESC")
    List<CajaMovimiento> listar(@Param("idEmpresa") Integer idEmpresa,
                                @Param("idEmpleado") Integer idEmpleado,
                                Pageable pagina);

    /** Saldo de un medio dentro de una sesión de caja. */
    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM CajaMovimiento m "
            + "WHERE m.sesion.idSesion = :idSesion "
            + "AND m.medio = :medio")
    BigDecimal sumarPorMedioSesion(@Param("idSesion") Integer idSesion,
                                   @Param("medio") String medio);

    /** Movimientos de una sesión de caja. */
    @EntityGraph(attributePaths = {"venta"})
    @Query("SELECT m FROM CajaMovimiento m "
            + "WHERE m.sesion.idSesion = :idSesion "
            + "ORDER BY m.fecha DESC, m.idMovimiento DESC")
    List<CajaMovimiento> listarPorSesion(@Param("idSesion") Integer idSesion,
                                         Pageable pagina);
}
