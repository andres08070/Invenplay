package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Inventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioInventario extends JpaRepository<Inventario, Integer> {

    // Total de productos registrados por un usuario (empresa)
    long countByUsuario_IdUsuario(Integer idUsuario);

    // Productos cuyo stock está en el umbral o por debajo de él
    long countByUsuario_IdUsuarioAndCantidadLessThanEqual(Integer idUsuario, BigDecimal cantidad);

    // Listado de productos de una empresa
    List<Inventario> findByUsuario_IdUsuarioOrderByNombreAsc(Integer idUsuario);

    // Producto por código dentro de la empresa (código único por usuario)
    Optional<Inventario> findByUsuario_IdUsuarioAndCodigoIgnoreCase(Integer idUsuario, String codigo);

    // Producto por código de barras dentro de la empresa
    Optional<Inventario> findByUsuario_IdUsuarioAndCodigoBarrasIgnoreCase(Integer idUsuario, String codigoBarras);

    // ------------------------- Inventario por local -------------------------

    List<Inventario> findByUsuario_IdUsuarioAndEmpleado_IdUsuarioOrderByNombreAsc(
            Integer idUsuario, Integer idEmpleado);

    long countByUsuario_IdUsuarioAndEmpleado_IdUsuario(
            Integer idUsuario, Integer idEmpleado);

    long countByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCantidadLessThanEqual(
            Integer idUsuario, Integer idEmpleado, BigDecimal cantidad);

    Optional<Inventario> findByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCodigoIgnoreCase(
            Integer idUsuario, Integer idEmpleado, String codigo);

    Optional<Inventario> findByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCodigoBarrasIgnoreCase(
            Integer idUsuario, Integer idEmpleado, String codigoBarras);

    @Query("SELECT COALESCE(SUM(i.cantidad), 0) FROM Inventario i "
            + "WHERE i.usuario.idUsuario = :idUsuario "
            + "AND i.empleado.idUsuario = :idEmpleado")
    BigDecimal sumarCantidadLocal(@Param("idUsuario") Integer idUsuario,
                                  @Param("idEmpleado") Integer idEmpleado);

    // ------------------------- Fotografías -------------------------

    // Productos que apuntan al mismo archivo. Se usa antes de borrar una
    // imagen para no eliminar una fotografía compartida.
    long countByImagenRuta(String imagenRuta);

    // Producto con empresa y local cargados, para autorizar su fotografía
    // sin depender de la sesión de Hibernate abierta.
    @Query("SELECT i FROM Inventario i "
            + "JOIN FETCH i.usuario "
            + "LEFT JOIN FETCH i.empleado "
            + "WHERE i.idProducto = :idProducto")
    Optional<Inventario> findConRelaciones(@Param("idProducto") Integer idProducto);

    // Fotografías de los productos de una cuenta (empresa o local), para
    // borrar los archivos cuando se elimina la cuenta.
    @Query("SELECT i.imagenRuta FROM Inventario i "
            + "JOIN i.usuario u "
            + "LEFT JOIN i.empleado e "
            + "WHERE i.imagenRuta IS NOT NULL "
            + "AND (u.idUsuario = :idCuenta OR e.idUsuario = :idCuenta)")
    List<String> findImagenesDeCuenta(@Param("idCuenta") Integer idCuenta);

    // De una lista de archivos, los que todavía usa algún producto.
    @Query("SELECT DISTINCT i.imagenRuta FROM Inventario i "
            + "WHERE i.imagenRuta IN :claves")
    List<String> findImagenesEnUso(@Param("claves") java.util.Collection<String> claves);
}
