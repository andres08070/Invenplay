package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.PlanLocal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioPlanLocal extends JpaRepository<PlanLocal, Integer> {

    List<PlanLocal> findByActivoTrueOrderByOrdenAscLocalesAsc();

    List<PlanLocal> findAllByOrderByOrdenAscLocalesAsc();

    Optional<PlanLocal> findByLocales(Integer locales);
}
