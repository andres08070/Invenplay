package com.invenplay.demo.BD;

/**
 * Cuerpo de las peticiones para crear o editar usuarios desde el
 * panel de administración.
 */
public class UsuarioAdminRequest {

    private String nombreEmpresa;
    private String nit;
    private String correo;
    private String contrasena;
    private String telefono;
    private String direccion;
    private String rol;
    private String estado;
    private Integer diasSuscripcion;
    // Empresa a la que se asocia un empleado o vendedor (roles locales).
    private Integer idEmpresa;

    // Empleado del que depende un vendedor (solo para el rol Vendedor).
    private Integer idEmpleado;

    public String getNombreEmpresa() {
        return nombreEmpresa;
    }

    public void setNombreEmpresa(String nombreEmpresa) {
        this.nombreEmpresa = nombreEmpresa;
    }

    public String getNit() {
        return nit;
    }

    public void setNit(String nit) {
        this.nit = nit;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getContrasena() {
        return contrasena;
    }

    public void setContrasena(String contrasena) {
        this.contrasena = contrasena;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public Integer getDiasSuscripcion() {
        return diasSuscripcion;
    }

    public void setDiasSuscripcion(Integer diasSuscripcion) {
        this.diasSuscripcion = diasSuscripcion;
    }

    public Integer getIdEmpresa() {
        return idEmpresa;
    }

    public void setIdEmpresa(Integer idEmpresa) {
        this.idEmpresa = idEmpresa;
    }

    public Integer getIdEmpleado() {
        return idEmpleado;
    }

    public void setIdEmpleado(Integer idEmpleado) {
        this.idEmpleado = idEmpleado;
    }
}
