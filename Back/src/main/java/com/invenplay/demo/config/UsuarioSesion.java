package com.invenplay.demo.config;

import com.invenplay.demo.Servicio.EmpresaUtil;

import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Identidad autenticada que se guarda en la sesión HTTP.
 *
 * <p>Es un objeto plano (sin referencias a entidades JPA) para que pueda
 * serializarse en la sesión. Los datos de la empresa efectiva se calculan al
 * iniciar sesión: un empleado o vendedor conserva su propio idUsuario, pero su
 * idEmpresa, NIT, nombre y suscripción son los de la empresa a la que
 * pertenece.</p>
 */
public record UsuarioSesion(
        Integer idUsuario,
        Integer idEmpresa,
        Integer idEmpleado,
        String nombre,
        String nombreEmpresa,
        String nit,
        String correo,
        String rol,
        boolean suscripcionHeredada,
        OffsetDateTime fechaExpiracion
) implements Serializable {

    public static final String ROL_ADMINISTRADOR = "Administrador";
    public static final String ROL_EMPRESA = "Empresa";
    public static final String ROL_EMPLEADO = "Empleado";
    public static final String ROL_VENDEDOR = "Vendedor";

    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    public boolean esAdministrador() {
        return ROL_ADMINISTRADOR.equalsIgnoreCase(rol);
    }

    public boolean esEmpleado() {
        return ROL_EMPLEADO.equalsIgnoreCase(rol);
    }

    public boolean esVendedor() {
        return ROL_VENDEDOR.equalsIgnoreCase(rol);
    }

    public boolean esEmpresa() {
        return ROL_EMPRESA.equalsIgnoreCase(rol);
    }

    /**
     * Empleado y vendedor son cuentas de local: viven dentro de una empresa y
     * heredan de ella el NIT y la suscripción. El vendedor además depende de
     * un empleado concreto, que es el dueño del inventario que puede vender.
     */
    public boolean esLocal() {
        return esEmpleado() || esVendedor();
    }

    /**
     * Id del local (empleado) sobre el que opera la sesión: el propio
     * empleado o el empleado del que depende el vendedor. {@code null} para
     * empresa y administrador.
     */
    public Integer idLocal() {
        return esLocal() ? idEmpleado : null;
    }

    /**
     * Solo el empleado administra el inventario (registrar, reponer, restar y
     * eliminar productos). El vendedor únicamente consulta y vende.
     */
    public boolean puedeGestionarInventario() {
        return esEmpleado();
    }

    public String getEmpresaPrefijo() {
        return EmpresaUtil.prefijo(nit, idEmpresa);
    }

    /**
     * La suscripción está vigente cuando existe una fecha de fin futura.
     * Un administrador nunca queda bloqueado por suscripción.
     */
    public boolean tieneSuscripcionVigente() {
        if (esAdministrador()) {
            return true;
        }
        return fechaExpiracion != null
                && fechaExpiracion.isAfter(OffsetDateTime.now());
    }
}
