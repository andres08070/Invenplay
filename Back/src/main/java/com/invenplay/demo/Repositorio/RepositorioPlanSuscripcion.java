package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.PlanSuscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioPlanSuscripcion
        extends JpaRepository<PlanSuscripcion, Integer> {

    /** Planes que se ofrecen en el panel de la empresa. */
    List<PlanSuscripcion> findByActivoTrueOrderByOrdenAscDiasAsc();

    /** Todos los planes, incluidos los desactivados (panel admin). */
    List<PlanSuscripcion> findAllByOrderByOrdenAscDiasAsc();

    Optional<PlanSuscripcion> findByDias(Integer dias);
}
