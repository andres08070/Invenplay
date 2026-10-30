package com.invenplay.demo.BD;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/**
 * Caché de los productos consultados por código de barras en Open Food Facts.
 * Guarda también los "no encontrados" para no repetir la consulta.
 */
@Entity
@Table(name = "productos_barcode_cache")
public class ProductoBarcodeCache {

    @Id
    @Column(name = "codigo_barras", length = 20)
    private String codigoBarras;

    @Column(name = "encontrado", nullable = false)
    private boolean encontrado;

    @Column(name = "nombre", length = 200)
    private String nombre;

    @Column(name = "marca", length = 120)
    private String marca;

    @Column(name = "categoria", length = 80)
    private String categoria;

    @Column(name = "contenido", length = 80)
    private String contenido;

    @Column(name = "imagen_url", length = 500)
    private String imagenUrl;

    @Column(name = "fecha_consulta", nullable = false)
    private OffsetDateTime fechaConsulta;

    public ProductoBarcodeCache() {
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public void setCodigoBarras(String codigoBarras) {
        this.codigoBarras = codigoBarras;
    }

    public boolean isEncontrado() {
        return encontrado;
    }

    public void setEncontrado(boolean encontrado) {
        this.encontrado = encontrado;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public String getContenido() {
        return contenido;
    }

    public void setContenido(String contenido) {
        this.contenido = contenido;
    }

    public String getImagenUrl() {
        return imagenUrl;
    }

    public void setImagenUrl(String imagenUrl) {
        this.imagenUrl = imagenUrl;
    }

    public OffsetDateTime getFechaConsulta() {
        return fechaConsulta;
    }

    public void setFechaConsulta(OffsetDateTime fechaConsulta) {
        this.fechaConsulta = fechaConsulta;
    }
}
