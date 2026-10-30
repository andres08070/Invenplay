package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Auditoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;

@Repository
public interface RepositorioAuditoria extends JpaRepository<Auditoria, Long> {

    /**
     * Cuenta los movimientos de inventario de un usuario dentro de un rango
     * de fechas. El trigger de auditoría llena id_usuario_resp cuando la
     * aplicación define app.id_usuario_actual; si viene vacío, se toma el
     * usuario desde el JSON del registro afectado.
     */
    @Query(value =
           "SELECT COUNT(*) FROM auditoria a " +
           "WHERE a.tabla = 'inventario' " +
           "AND a.fecha >= :inicio AND a.fecha < :fin " +
           "AND COALESCE(" +
           "  a.id_usuario_resp, " +
           "  CASE WHEN a.datos_nuevos IS NOT NULL THEN (a.datos_nuevos->>'id_usuario')::int END, " +
           "  CASE WHEN a.datos_anteriores IS NOT NULL THEN (a.datos_anteriores->>'id_usuario')::int END" +
           ") = :idUsuario",
           nativeQuery = true)
    long contarMovimientosEntre(@Param("idUsuario") Integer idUsuario,
                                @Param("inicio") OffsetDateTime inicio,
                                @Param("fin") OffsetDateTime fin);
}
