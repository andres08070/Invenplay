package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.ConfiguracionPagos;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RepositorioConfiguracionPagos
        extends JpaRepository<ConfiguracionPagos, Integer> {
}
