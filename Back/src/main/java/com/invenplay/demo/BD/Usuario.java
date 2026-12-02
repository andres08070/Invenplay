package com.invenplay.demo.BD;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Integer idUsuario;

    @Column(name = "nombre_empresa", nullable = false, length = 120)
    private String nombreEmpresa;

    // Las cuentas de empleado y vendedor no tienen NIT propio: usan el de
    // su empresa.
    @Column(name = "nit", unique = true, length = 20)
    private String nit;

    @Column(name = "correo", nullable = false, unique = true, length = 120)
    private String correo;

    @Column(name = "contrasena", nullable = false)
    private String contrasena;

    @Column(name = "telefono", length = 20)
    private String telefono;

    @Column(name = "direccion", length = 150)
    private String direccion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_rol", nullable = false)
    private Rol rol;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_estado", nullable = false)
    private Estado estado;

    // Empresa a la que pertenece un empleado o vendedor. Es NULL para
    // empresas, administradores y para cualquier cuenta sin empresa asociada.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa")
    private Usuario empresa;

    // Empleado (local) del que depende un vendedor. Es NULL para el resto de
    // cuentas. La jerarquia es Empresa -> Empleado -> Vendedor.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empleado")
    private Usuario empleado;

    // La BD la llena con DEFAULT NOW()
    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private OffsetDateTime fechaRegistro;

    @Column(name = "fecha_fin_suscripcion")
    private OffsetDateTime fechaFinSuscripcion;

    /**
     * Cupos de locales adicionales comprados. La membresía incluye 1 local;
     * cada compra suma cupos y la empresa puede crear un local por cupo.
     */
    @Column(name = "locales_extra", nullable = false)
    private int localesExtra;

    /**
     * Marca que el local se inactivó porque su licencia venció (no porque el
     * administrador lo desactivara). Al comprar licencias de nuevo se
     * reactiva en orden.
     */
    @Column(name = "bloqueado_por_licencia", nullable = false)
    private boolean bloqueadoPorLicencia;

    public Usuario() {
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

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public Estado getEstado() {
        return estado;
    }

    public void setEstado(Estado estado) {
        this.estado = estado;
    }

    public Usuario getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Usuario empresa) {
        this.empresa = empresa;
    }

    public Usuario getEmpleado() {
        return empleado;
    }

    public void setEmpleado(Usuario empleado) {
        this.empleado = empleado;
    }

    public OffsetDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    public OffsetDateTime getFechaFinSuscripcion() {
        return fechaFinSuscripcion;
    }

    public void setFechaFinSuscripcion(OffsetDateTime fechaFinSuscripcion) {
        this.fechaFinSuscripcion = fechaFinSuscripcion;
    }

    public int getLocalesExtra() {
        return localesExtra;
    }

    public void setLocalesExtra(int localesExtra) {
        this.localesExtra = localesExtra;
    }

    public boolean isBloqueadoPorLicencia() {
        return bloqueadoPorLicencia;
    }

    public void setBloqueadoPorLicencia(boolean bloqueadoPorLicencia) {
        this.bloqueadoPorLicencia = bloqueadoPorLicencia;
    }
}
