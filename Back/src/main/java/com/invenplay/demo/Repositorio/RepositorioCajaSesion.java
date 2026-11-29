package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.CajaSesion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioCajaSesion
        extends JpaRepository<CajaSesion, Integer> {

    @EntityGraph(attributePaths = {"empleado"})
    Optional<CajaSesion> findFirstByEmpleado_IdUsuarioAndEstadoOrderByFechaAperturaDesc(
            Integer idEmpleado, String estado);

    @EntityGraph(attributePaths = {"empleado"})
    Optional<CajaSesion> findFirstByEmpleado_IdUsuarioAndEstadoOrderByFechaCierreDesc(
            Integer idEmpleado, String estado);

    @EntityGraph(attributePaths = {"empleado"})
    List<CajaSesion> findTop10ByEmpleado_IdUsuarioAndEstadoOrderByFechaCierreDesc(
            Integer idEmpleado, String estado);

    @EntityGraph(attributePaths = {"empleado"})
    @Query("SELECT s FROM CajaSesion s "
            + "WHERE s.usuario.idUsuario = :idEmpresa "
            + "AND s.estado = 'CERRADA' "
            + "AND s.fechaCierre >= :inicio "
            + "AND s.fechaCierre < :fin "
            + "AND (:idEmpleado = 0 OR s.empleado.idUsuario = :idEmpleado) "
            + "ORDER BY s.fechaCierre DESC")
    List<CajaSesion> buscarCierres(@Param("idEmpresa") Integer idEmpresa,
                                   @Param("idEmpleado") int idEmpleado,
                                   @Param("inicio") OffsetDateTime inicio,
                                   @Param("fin") OffsetDateTime fin);

    @Query("SELECT COUNT(s) FROM CajaSesion s "
            + "WHERE s.empleado.idUsuario = :idEmpleado "
            + "AND s.estado = 'ABIERTA'")
    long contarAbiertas(@Param("idEmpleado") Integer idEmpleado);
}
