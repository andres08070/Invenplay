/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.invenplay.demo.BD;

public class UsuarioCredencialesDto {
    private Integer id;
    private String correo;
    private String contrasena;
    private Rol rol;
    // Constructor
    public UsuarioCredencialesDto(String correo, String contrasena, Rol rol,Integer id) {
        this.correo = correo;
        this.contrasena = contrasena;
        this.rol= rol;
        this.id=id;
    }

    // Getters y Setters
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasena) { this.contrasena = contrasena; }

    public Rol getRol() { return rol;}
    public void setRol(Rol rol) { this.rol = rol; }

    public Integer getId() {return id;}
    public void setId(Integer id) {this.id = id;}


    
    
}