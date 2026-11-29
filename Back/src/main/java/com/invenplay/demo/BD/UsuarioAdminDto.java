package com.invenplay.demo.BD;

import java.time.OffsetDateTime;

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
    private final Integer idEmpresa;
    private final String empresaNombre;
    private final Integer idEmpleado;
    private final String empleadoNombre;
    private boolean sesionActiva;

    public UsuarioAdminDto(Usuario usuario) {
        Usuario empresa = usuario.getEmpresa();
        Usuario empleado = usuario.getEmpleado();

        this.idUsuario = usuario.getIdUsuario();
        this.nombreEmpresa = usuario.getNombreEmpresa();
        // El NIT y la suscripción efectivos de un empleado son los de su empresa.
        this.nit = empresa != null && empresa.getNit() != null
                ? empresa.getNit()
                : usuario.getNit();
        this.correo = usuario.getCorreo();
        this.telefono = usuario.getTelefono();
        this.direccion = usuario.getDireccion();
        this.rol = usuario.getRol() != null ? usuario.getRol().getNombre() : null;
        this.estado = usuario.getEstado() != null ? usuario.getEstado().getNombre() : null;
        this.fechaRegistro = usuario.getFechaRegistro() != null
                ? usuario.getFechaRegistro().toString()
                : null;

        OffsetDateTime finSuscripcion = empresa != null
                ? empresa.getFechaFinSuscripcion()
                : usuario.getFechaFinSuscripcion();
        this.fechaFinSuscripcion = finSuscripcion != null
                ? finSuscripcion.toString()
                : null;

        this.idEmpresa = empresa != null ? empresa.getIdUsuario() : null;
        this.empresaNombre = empresa != null ? empresa.getNombreEmpresa() : null;
        this.idEmpleado = empleado != null ? empleado.getIdUsuario() : null;
        this.empleadoNombre = empleado != null ? empleado.getNombreEmpresa() : null;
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

    public Integer getIdEmpresa() {
        return idEmpresa;
    }

    public String getEmpresaNombre() {
        return empresaNombre;
    }

    public Integer getIdEmpleado() {
        return idEmpleado;
    }

    public String getEmpleadoNombre() {
        return empleadoNombre;
    }

    /** Un empleado hereda la suscripción de su empresa. */
    public boolean isSuscripcionHeredada() {
        return idEmpresa != null;
    }

    /** Indica si la cuenta tiene una sesión abierta ahora mismo. */
    public boolean isSesionActiva() {
        return sesionActiva;
    }

    public void setSesionActiva(boolean sesionActiva) {
        this.sesionActiva = sesionActiva;
    }
}
