package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.DevolucionVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RepositorioDevolucion
        extends JpaRepository<DevolucionVenta, Integer> {

    Optional<DevolucionVenta> findByVenta_IdVenta(Integer idVenta);

    boolean existsByVenta_IdVenta(Integer idVenta);
}
