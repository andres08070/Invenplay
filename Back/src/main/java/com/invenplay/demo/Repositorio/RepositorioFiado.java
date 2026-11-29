package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.Fiado;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioFiado extends JpaRepository<Fiado, Integer> {

    /**
     * Fiados de una empresa, opcionalmente acotados a un local y/o a un
     * vendedor. {@code 0} significa "sin filtro"; {@code estado} vacío
     * devuelve todos los estados.
     */
    @EntityGraph(attributePaths = {"empleado", "vendedor", "venta"})
    @Query("SELECT f FROM Fiado f "
            + "WHERE f.usuario.idUsuario = :idEmpresa "
            + "AND (:idEmpleado = 0 OR f.empleado.idUsuario = :idEmpleado) "
            + "AND (:idVendedor = 0 OR f.vendedor.idUsuario = :idVendedor) "
            + "AND (:estado = '' OR f.estado = :estado) "
            + "ORDER BY f.fecha DESC, f.idFiado DESC")
    List<Fiado> buscar(@Param("idEmpresa") Integer idEmpresa,
                       @Param("idEmpleado") int idEmpleado,
                       @Param("idVendedor") int idVendedor,
                       @Param("estado") String estado);

    @EntityGraph(attributePaths = {"empleado", "vendedor", "venta", "usuario"})
    @Query("SELECT f FROM Fiado f WHERE f.idFiado = :idFiado")
    Optional<Fiado> findConRelaciones(@Param("idFiado") Integer idFiado);

    Optional<Fiado> findByVenta_IdVenta(Integer idVenta);
}
