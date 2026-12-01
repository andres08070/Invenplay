package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.PagoSuscripcion;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioPagoSuscripcion
        extends JpaRepository<PagoSuscripcion, Integer> {

    Optional<PagoSuscripcion> findByReferencia(String referencia);

    /**
     * Bloquea la fila del pago mientras se aplica el resultado de la
     * pasarela. Dos avisos simultáneos de Wompi (o un aviso y la consulta de
     * estado) no pueden sumar los días dos veces.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PagoSuscripcion p WHERE p.referencia = :referencia")
    Optional<PagoSuscripcion> findByReferenciaParaActualizar(
            @Param("referencia") String referencia);

    Optional<PagoSuscripcion> findByIdTransaccion(String idTransaccion);

    @EntityGraph(attributePaths = {"empresa"})
    List<PagoSuscripcion> findTop20ByEmpresa_IdUsuarioOrderByFechaCreacionDesc(
            Integer idEmpresa);

    @EntityGraph(attributePaths = {"empresa", "plan"})
    List<PagoSuscripcion> findTop100ByOrderByFechaCreacionDesc();

    /**
     * Pagos con filtros para el panel de administración.
     *
     * <p>Los parámetros llegan siempre con valor (lista de estados, fecha
     * mínima y texto entre comodines): así la consulta no depende de
     * comparaciones {@code :parametro IS NULL}, que dan problemas de tipos en
     * PostgreSQL.</p>
     */
    @EntityGraph(attributePaths = {"empresa"})
    @Query("""
            SELECT p FROM PagoSuscripcion p
            WHERE p.estado IN :estados
              AND p.fechaCreacion >= :desde
              AND (LOWER(p.empresa.nombreEmpresa) LIKE :texto
                   OR LOWER(p.empresa.correo) LIKE :texto
                   OR LOWER(COALESCE(p.empresa.nit, '')) LIKE :texto
                   OR LOWER(p.referencia) LIKE :texto)
            ORDER BY p.fechaCreacion DESC
            """)
    List<PagoSuscripcion> buscar(@Param("estados") List<String> estados,
                                 @Param("desde") OffsetDateTime desde,
                                 @Param("texto") String texto,
                                 Pageable pagina);

    long countByEstado(String estado);
}
