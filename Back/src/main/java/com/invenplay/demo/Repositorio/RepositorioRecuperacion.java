package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.RecuperacionContrasena;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
public interface RepositorioRecuperacion
        extends JpaRepository<RecuperacionContrasena, Integer> {

    Optional<RecuperacionContrasena>
            findTopByUsuario_IdUsuarioAndUsadoFalseOrderByFechaCreacionDesc(
                    Integer idUsuario);

    long countByUsuario_IdUsuarioAndFechaCreacionAfter(
            Integer idUsuario, OffsetDateTime desde);

    long countByIpAndFechaCreacionAfter(String ip, OffsetDateTime desde);
}
