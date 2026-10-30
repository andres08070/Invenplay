package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioCategoria extends JpaRepository<Categoria, Integer> {

    // Categorías ordenadas alfabéticamente para el listado desplegable
    List<Categoria> findAllByOrderByNombreAsc();

    // Búsqueda sin distinguir mayúsculas para validar lo que llega del formulario
    Optional<Categoria> findByNombreIgnoreCase(String nombre);
}
