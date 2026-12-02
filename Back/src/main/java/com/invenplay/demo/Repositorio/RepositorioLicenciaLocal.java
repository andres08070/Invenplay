package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.LicenciaLocal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface RepositorioLicenciaLocal
        extends JpaRepository<LicenciaLocal, Integer> {

    /** Locales cubiertos por licencias vigentes a una fecha dada. */
    @Query("""
            SELECT COALESCE(SUM(l.locales), 0) FROM LicenciaLocal l
            WHERE l.empresa.idUsuario = :idEmpresa
              AND l.fechaFin > :ahora
            """)
    long localesVigentes(@Param("idEmpresa") Integer idEmpresa,
                         @Param("ahora") OffsetDateTime ahora);

    /** Licencias vigentes de la empresa, para mostrar el próximo vencimiento. */
    List<LicenciaLocal> findByEmpresa_IdUsuarioAndFechaFinAfterOrderByFechaFinAsc(
            Integer idEmpresa, OffsetDateTime ahora);
}
