package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.EmpleadoDto;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Datos de la empresa para su propio panel. Solo expone lo que la cuenta de
 * empresa puede ver de sí misma; la administración de usuarios sigue en
 * manos del administrador.
 */
@Service
public class EmpresaServicio {

    private final RepositorioUsuario repositorioUsuario;

    public EmpresaServicio(RepositorioUsuario repositorioUsuario) {
        this.repositorioUsuario = repositorioUsuario;
    }

    /**
     * Empleados asociados a la empresa indicada. El id de la empresa sale
     * siempre de la sesión, nunca de un parámetro del cliente.
     */
    @Transactional(readOnly = true)
    public List<EmpleadoDto> listarEmpleados(Integer idEmpresa) {
        return repositorioUsuario.findEmpleadosDeEmpresa(idEmpresa).stream()
                .map(usuario -> new EmpleadoDto(
                        usuario.getIdUsuario(),
                        usuario.getNombreEmpresa(),
                        usuario.getCorreo(),
                        usuario.getRol() != null ? usuario.getRol().getNombre() : null,
                        usuario.getEstado() != null ? usuario.getEstado().getNombre() : null,
                        usuario.getFechaRegistro() != null
                                ? usuario.getFechaRegistro().toString()
                                : null))
                .toList();
    }
}
