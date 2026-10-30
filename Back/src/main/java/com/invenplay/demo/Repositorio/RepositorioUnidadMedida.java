package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.UnidadMedida;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioUnidadMedida extends JpaRepository<UnidadMedida, Integer> {

    // Unidades ordenadas para el listado desplegable
    List<UnidadMedida> findAllByOrderByNombreAsc();

    // Validación sin distinguir mayúsculas de lo que llega del formulario
    Optional<UnidadMedida> findByNombreIgnoreCase(String nombre);
}
