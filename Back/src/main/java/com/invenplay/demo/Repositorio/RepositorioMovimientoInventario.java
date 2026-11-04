package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.MovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RepositorioMovimientoInventario
        extends JpaRepository<MovimientoInventario, Integer> {
}
