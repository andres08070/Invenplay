package com.invenplay.demo.BD;

/**
 * Datos que envía el dashboard al editar el nombre y el correo
 * del usuario en el modal de configuración.
 */
public class PerfilRequest {

    private Integer idUsuario;
    private String nombreEmpresa;
    private String correo;

    public PerfilRequest() {
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Integer idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getNombreEmpresa() {
        return nombreEmpresa;
    }

    public void setNombreEmpresa(String nombreEmpresa) {
        this.nombreEmpresa = nombreEmpresa;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }
}
