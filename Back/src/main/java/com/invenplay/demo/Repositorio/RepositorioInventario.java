package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Inventario;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
