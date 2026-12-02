/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.UsuarioCredencialesDto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
     * Bloquea la fila del local mientras se valida y registra un retiro de
     * caja, para que dos retiros simultáneos no puedan dejar el saldo
     * negativo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE u.idUsuario = :idUsuario")
    Optional<Usuario> findByIdParaCaja(@Param("idUsuario") Integer idUsuario);

    /**
     * Carga la cuenta con rol, estado, empresa y empleado del que depende
     * (para un vendedor), con sus propios roles y estados, para construir la
     * identidad de sesión sin consultas perezosas fuera de la transacción.
     */
    @EntityGraph(attributePaths = {
            "rol",
            "estado",
            "empresa",
            "empresa.rol",
            "empresa.estado",
            "empleado",
            "empleado.rol",
            "empleado.estado",
            "empleado.empresa"
    })
    @Query("SELECT u FROM Usuario u WHERE u.idUsuario = :idUsuario")
    Optional<Usuario> findConRelaciones(@Param("idUsuario") Integer idUsuario);

    @EntityGraph(attributePaths = {
            "rol",
            "estado",
            "empresa",
            "empresa.rol",
            "empresa.estado",
            "empleado",
            "empleado.rol",
            "empleado.estado",
            "empleado.empresa"
    })
    @Query("SELECT u FROM Usuario u WHERE LOWER(u.correo) = LOWER(:correo)")
    Optional<Usuario> findConRelacionesPorCorreo(@Param("correo") String correo);

    // Empleados asociados a una empresa
    long countByEmpresa_IdUsuario(Integer idEmpresa);

    // Empleados de una empresa (sin contar vendedores).
    long countByEmpresa_IdUsuarioAndRol_NombreIgnoreCase(
            Integer idEmpresa, String rol);

    // Locales activos de una empresa (los que ocupan cupo).
    long countByEmpresa_IdUsuarioAndRol_NombreIgnoreCaseAndEstado_NombreIgnoreCase(
            Integer idEmpresa, String rol, String estado);

    /** Empresas, con su rol cargado, para la sincronización de locales. */
    @EntityGraph(attributePaths = {"rol", "estado"})
    java.util.List<Usuario> findByRol_NombreIgnoreCase(String rol);

    // Vendedores que dependen de un empleado.
    long countByEmpleado_IdUsuario(Integer idEmpleado);

    /**
     * Empleados y vendedores asociados a una empresa, con su rol y estado
     * cargados para poder mostrarlos en el panel de la empresa.
     */
    @EntityGraph(attributePaths = {"rol", "estado"})
    @Query("SELECT u FROM Usuario u WHERE u.empresa.idUsuario = :idEmpresa "
            + "ORDER BY u.nombreEmpresa ASC")
    java.util.List<Usuario> findEmpleadosDeEmpresa(@Param("idEmpresa") Integer idEmpresa);

    /**
     * Vendedores que dependen de un empleado concreto, para el panel del
     * empleado y el formulario de administración.
     */
    @EntityGraph(attributePaths = {"rol", "estado"})
    @Query("SELECT u FROM Usuario u WHERE u.empleado.idUsuario = :idEmpleado "
            + "ORDER BY u.nombreEmpresa ASC")
    java.util.List<Usuario> findVendedoresDeEmpleado(
            @Param("idEmpleado") Integer idEmpleado);

    // Administradores activos: se usa para impedir que se elimine el último.
    long countByRol_NombreIgnoreCaseAndEstado_NombreIgnoreCase(
            String rol, String estado);
}
