/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.UsuarioCredencialesDto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface  RepositorioUsuario extends JpaRepository<Usuario, Integer> {

    @Query("SELECT NEW com.invenplay.demo.BD.UsuarioCredencialesDto(u.correo, u.contrasena,u.rol,u.id) " +
           "FROM Usuario u WHERE u.correo = :correo")
    Optional<UsuarioCredencialesDto> findCorreoYContrasenaByCorreo(@Param("correo") String correo);

    Optional<Usuario> findByIdUsuario(Integer idUsuario);
    Optional<Usuario> findByCorreo(String correo);
    Optional<Usuario> findByCorreoIgnoreCase(String correo);
    Optional<Usuario> findByNit(String nit);

    /**
     * Carga la cuenta con rol, estado y empresa (y el rol/estado de la
     * empresa) para construir la identidad de sesión sin consultas perezosas
     * fuera de la transacción.
     */
    @EntityGraph(attributePaths = {
            "rol",
            "estado",
            "empresa",
            "empresa.rol",
            "empresa.estado"
    })
    @Query("SELECT u FROM Usuario u WHERE u.idUsuario = :idUsuario")
    Optional<Usuario> findConRelaciones(@Param("idUsuario") Integer idUsuario);

    @EntityGraph(attributePaths = {
            "rol",
            "estado",
            "empresa",
            "empresa.rol",
            "empresa.estado"
    })
    @Query("SELECT u FROM Usuario u WHERE LOWER(u.correo) = LOWER(:correo)")
    Optional<Usuario> findConRelacionesPorCorreo(@Param("correo") String correo);

    // Empleados asociados a una empresa
    long countByEmpresa_IdUsuario(Integer idEmpresa);

    /**
     * Empleados asociados a una empresa, con su rol y estado cargados para
     * poder mostrarlos en el panel de la empresa.
     */
    @EntityGraph(attributePaths = {"rol", "estado"})
    @Query("SELECT u FROM Usuario u WHERE u.empresa.idUsuario = :idEmpresa "
            + "ORDER BY u.nombreEmpresa ASC")
    java.util.List<Usuario> findEmpleadosDeEmpresa(@Param("idEmpresa") Integer idEmpresa);

    // Administradores activos: se usa para impedir que se elimine el último.
    long countByRol_NombreIgnoreCaseAndEstado_NombreIgnoreCase(
            String rol, String estado);
}
