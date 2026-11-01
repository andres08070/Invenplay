package com.invenplay.demo.BD;

/**
 * Datos de un usuario que se muestran en el panel de administración.
 * Evita exponer la contraseña y aplana las relaciones rol/estado.
 */
public class UsuarioAdminDto {

    private final Integer idUsuario;
    private final String nombreEmpresa;
    private final String nit;
    private final String correo;
    private final String telefono;
    private final String direccion;
    private final String rol;
    private final String estado;
    private final String fechaRegistro;
    private final String fechaFinSuscripcion;

    public UsuarioAdminDto(Usuario usuario) {
        this.idUsuario = usuario.getIdUsuario();
        this.nombreEmpresa = usuario.getNombreEmpresa();
        this.nit = usuario.getNit();
        this.correo = usuario.getCorreo();
        this.telefono = usuario.getTelefono();
        this.direccion = usuario.getDireccion();
        this.rol = usuario.getRol() != null ? usuario.getRol().getNombre() : null;
        this.estado = usuario.getEstado() != null ? usuario.getEstado().getNombre() : null;
        this.fechaRegistro = usuario.getFechaRegistro() != null
                ? usuario.getFechaRegistro().toString()
                : null;
        this.fechaFinSuscripcion = usuario.getFechaFinSuscripcion() != null
                ? usuario.getFechaFinSuscripcion().toString()
                : null;
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public String getNombreEmpresa() {
        return nombreEmpresa;
    }

    public String getNit() {
        return nit;
    }

    public String getCorreo() {
        return correo;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getRol() {
        return rol;
    }

    public String getEstado() {
        return estado;
    }

    public String getFechaRegistro() {
        return fechaRegistro;
    }

    public String getFechaFinSuscripcion() {
        return fechaFinSuscripcion;
    }
}
