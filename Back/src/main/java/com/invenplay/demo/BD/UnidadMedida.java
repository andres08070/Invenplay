package com.invenplay.demo.BD;

import jakarta.persistence.*;

/**
 * Unidad de medida con la que se maneja un producto (Unidad, Caja, Kg, Lb...).
 */
@Entity
@Table(name = "unidades_medida")
public class UnidadMedida {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_unidad")
    private Integer idUnidad;

    @Column(name = "nombre", nullable = false, unique = true, length = 30)
    private String nombre;

    @Column(name = "abreviatura", nullable = false, length = 10)
    private String abreviatura;

    // Indica si la cantidad puede tener decimales (Kg, Lb, L...)
    @Column(name = "permite_decimales", nullable = false)
    private boolean permiteDecimales;

    public UnidadMedida() {
    }

    public Integer getIdUnidad() {
        return idUnidad;
    }

    public void setIdUnidad(Integer idUnidad) {
        this.idUnidad = idUnidad;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getAbreviatura() {
        return abreviatura;
    }

    public void setAbreviatura(String abreviatura) {
        this.abreviatura = abreviatura;
    }

    public boolean isPermiteDecimales() {
        return permiteDecimales;
    }

    public void setPermiteDecimales(boolean permiteDecimales) {
        this.permiteDecimales = permiteDecimales;
    }
}
