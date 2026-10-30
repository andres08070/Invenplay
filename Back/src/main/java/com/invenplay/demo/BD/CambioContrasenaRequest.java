package com.invenplay.demo.BD;

/**
 * Datos que envía el dashboard al cambiar la contraseña.
 */
public class CambioContrasenaRequest {

    private Integer idUsuario;
    private String contrasenaActual;
    private String contrasenaNueva;

    public CambioContrasenaRequest() {
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Integer idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getContrasenaActual() {
        return contrasenaActual;
    }

    public void setContrasenaActual(String contrasenaActual) {
        this.contrasenaActual = contrasenaActual;
    }

    public String getContrasenaNueva() {
        return contrasenaNueva;
    }

    public void setContrasenaNueva(String contrasenaNueva) {
        this.contrasenaNueva = contrasenaNueva;
    }
}
