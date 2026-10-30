package com.invenplay.demo.BD;

/**
 * Datos sugeridos por una fuente externa (Open Food Facts) para un código de barras.
 */
public class ProductoSugeridoDto {

    private String nombre;
    private String marca;
    private String categoria;
    private String contenido;
    private String imagenUrl;

    public ProductoSugeridoDto() {
    }

    public ProductoSugeridoDto(String nombre, String marca, String categoria,
                               String contenido, String imagenUrl) {
        this.nombre = nombre;
        this.marca = marca;
        this.categoria = categoria;
        this.contenido = contenido;
        this.imagenUrl = imagenUrl;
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
}
