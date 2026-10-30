package com.invenplay.demo.BD;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "auditoria")
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_auditoria")
    private Long idAuditoria;

    @Column(name = "tabla", nullable = false, length = 50)
    private String tabla;

    @Column(name = "id_registro", nullable = false)
    private Integer idRegistro;

    @Column(name = "accion", nullable = false, length = 10)
    private String accion;

    @Column(name = "id_usuario_resp")
    private Integer idUsuarioResp;

    @Column(name = "usuario_bd", nullable = false, length = 100)
    private String usuarioBd;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "datos_anteriores", columnDefinition = "jsonb")
    private String datosAnteriores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "datos_nuevos", columnDefinition = "jsonb")
    private String datosNuevos;

    // La BD la llena con DEFAULT NOW()
    @Column(name = "fecha", insertable = false, updatable = false)
    private OffsetDateTime fecha;

    public Auditoria() {
    }

    public Long getIdAuditoria() {
        return idAuditoria;
    }

    public String getTabla() {
        return tabla;
    }

    public Integer getIdRegistro() {
        return idRegistro;
    }

    public String getAccion() {
        return accion;
    }

    public Integer getIdUsuarioResp() {
        return idUsuarioResp;
    }

    public String getUsuarioBd() {
        return usuarioBd;
    }

    public String getDatosAnteriores() {
        return datosAnteriores;
    }

    public String getDatosNuevos() {
        return datosNuevos;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }
}
