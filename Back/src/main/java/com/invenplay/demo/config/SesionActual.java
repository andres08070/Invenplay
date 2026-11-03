package com.invenplay.demo.config;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Punto único para obtener la identidad efectiva dentro de los
 * controladores. Cualquier id de usuario o empresa que llegue por la
 * petición se contrasta con esta identidad.
 */
@Component
public class SesionActual {

    public UsuarioSesion usuario() {
        Authentication autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        if (autenticacion != null
                && autenticacion.getPrincipal() instanceof UsuarioSesion usuario) {
            return usuario;
        }

        throw new AccessDeniedException("No hay una sesión autenticada");
    }

    public Integer idUsuario() {
        return usuario().idUsuario();
    }

    public Integer idEmpresa() {
        return usuario().idEmpresa();
    }

    public boolean esAdministrador() {
        return usuario().esAdministrador();
    }

    /**
     * Devuelve la empresa sobre la que se puede operar.
     *
     * <p>Un administrador puede consultar cualquier empresa indicando su id.
     * Empresa y empleado solo pueden operar sobre su propia empresa: si el
     * id recibido no coincide se rechaza la petición en lugar de confiar en
     * el valor del cliente.</p>
     */
    public Integer empresaPermitida(Integer idSolicitado) {
        UsuarioSesion usuario = usuario();

        if (usuario.esAdministrador()) {
            return idSolicitado != null ? idSolicitado : usuario.idEmpresa();
        }

        if (idSolicitado != null && !idSolicitado.equals(usuario.idEmpresa())) {
            throw new AccessDeniedException(
                    "No puedes acceder a datos de otra empresa");
        }

        return usuario.idEmpresa();
    }
}
