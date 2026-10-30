package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Estado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RepositorioEstado extends JpaRepository<Estado, Integer> {

    Optional<Estado> findByNombreIgnoreCase(String nombre);
}
