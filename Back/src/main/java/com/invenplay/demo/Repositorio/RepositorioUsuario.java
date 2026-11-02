/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.invenplay.demo.Repositorio;


import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.UsuarioCredencialesDto;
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

    // Empleados asociados a una empresa
    long countByEmpresa_IdUsuario(Integer idEmpresa);
}