package com.invenplay.demo.config;

import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.util.Optional;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga y publica la identidad de la sesión. Toda la aplicación deriva el
 * usuario y la empresa desde aquí; nunca desde ids enviados por el cliente.
 */
@Service
public class SesionServicio {

    private final RepositorioUsuario repositorioUsuario;
    private final HttpSessionSecurityContextRepository repositorioContexto;

    public SesionServicio(
            RepositorioUsuario repositorioUsuario,
            HttpSessionSecurityContextRepository repositorioContexto) {
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioContexto = repositorioContexto;
    }

    /**
     * Relee la cuenta desde la base de datos y construye la identidad
     * efectiva. Devuelve vacío si la cuenta ya no existe, está inactiva o
     * su empresa dejó de ser válida.
     */
    @Transactional(readOnly = true)
    public Optional<UsuarioSesion> cargar(Integer idUsuario) {
        if (idUsuario == null) {
            return Optional.empty();
        }
        return repositorioUsuario.findConRelaciones(idUsuario)
                .flatMap(this::construir);
    }

    /**
     * Convierte una cuenta ya cargada en la identidad efectiva de sesión.
     * Un empleado hereda empresa, NIT y suscripción de su empresa; un
     * vendedor hereda lo mismo y además el empleado del que depende.
     */
    public Optional<UsuarioSesion> construir(Usuario cuenta) {
        if (cuenta == null
                || cuenta.getIdUsuario() == null
                || cuenta.getRol() == null
                || cuenta.getEstado() == null
                || cuenta.getCorreo() == null) {
            return Optional.empty();
        }

        String rol = cuenta.getRol().getNombre();
        if (rol == null
                || (!UsuarioSesion.ROL_ADMINISTRADOR.equalsIgnoreCase(rol)
                && !UsuarioSesion.ROL_EMPRESA.equalsIgnoreCase(rol)
                && !UsuarioSesion.ROL_EMPLEADO.equalsIgnoreCase(rol)
                && !UsuarioSesion.ROL_VENDEDOR.equalsIgnoreCase(rol))) {
            return Optional.empty();
        }

        if (!"Activo".equalsIgnoreCase(cuenta.getEstado().getNombre())) {
            return Optional.empty();
        }

        Usuario empresa = cuenta.getEmpresa();
        Usuario empleado = null;

        if (UsuarioSesion.ROL_EMPLEADO.equalsIgnoreCase(rol)
                || UsuarioSesion.ROL_VENDEDOR.equalsIgnoreCase(rol)) {
            // Un local sin empresa no tiene datos que operar y no debe
            // poder iniciar sesión.
            if (empresa == null
                    || empresa.getIdUsuario() == null
                    || empresa.getRol() == null
                    || !UsuarioSesion.ROL_EMPRESA.equalsIgnoreCase(empresa.getRol().getNombre())
                    || empresa.getEstado() == null
                    || !"Activo".equalsIgnoreCase(empresa.getEstado().getNombre())) {
                return Optional.empty();
            }

            if (UsuarioSesion.ROL_EMPLEADO.equalsIgnoreCase(rol)) {
                empleado = cuenta;
            } else {
                // El vendedor depende de un empleado activo de la misma
                // empresa. Sin ese empleado no tiene inventario que vender.
                Usuario jefe = cuenta.getEmpleado();

                if (jefe == null
                        || jefe.getIdUsuario() == null
                        || jefe.getRol() == null
                        || !UsuarioSesion.ROL_EMPLEADO.equalsIgnoreCase(
                                jefe.getRol().getNombre())
                        || jefe.getEstado() == null
                        || !"Activo".equalsIgnoreCase(jefe.getEstado().getNombre())
                        || jefe.getEmpresa() == null
                        || !empresa.getIdUsuario().equals(
                                jefe.getEmpresa().getIdUsuario())) {
                    return Optional.empty();
                }

                empleado = jefe;
            }
        } else {
            // Para empresa y administrador la empresa efectiva es la propia
            // cuenta, aunque por datos heredados tuviera una asociada.
            empresa = null;
        }

        Usuario efectiva = empresa != null ? empresa : cuenta;
        Integer idEmpleado = empleado != null ? empleado.getIdUsuario() : null;

        return Optional.of(new UsuarioSesion(
                cuenta.getIdUsuario(),
                efectiva.getIdUsuario(),
                idEmpleado,
                cuenta.getNombreEmpresa(),
                efectiva.getNombreEmpresa(),
                efectiva.getNit(),
                cuenta.getCorreo(),
                rol,
                empresa != null,
                efectiva.getFechaFinSuscripcion()
        ));
    }

    /**
     * Inicia una sesión autenticada. Si ya existía una sesión (por ejemplo,
     * una sesión anónima con token CSRF), se rota su identificador para
     * evitar fijación de sesión.
     */
    public void iniciar(HttpServletRequest request,
                        HttpServletResponse response,
                        UsuarioSesion usuario) {

        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            request.changeSessionId();
        } else {
            request.getSession(true);
        }

        publicar(request, response, usuario);
    }

    /**
     * Vuelve a publicar la identidad cuando el filtro detecta cambios de
     * rol, empresa o estado durante la sesión.
     */
    public void publicar(HttpServletRequest request,
                         HttpServletResponse response,
                         UsuarioSesion usuario) {

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                usuario, null, usuario.getAuthorities()));

        SecurityContextHolder.setContext(contexto);
        repositorioContexto.saveContext(contexto, request, response);
    }

    /**
     * Cierra la sesión en el servidor y limpia el contexto de seguridad.
     */
    public void cerrar(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
    }
}
