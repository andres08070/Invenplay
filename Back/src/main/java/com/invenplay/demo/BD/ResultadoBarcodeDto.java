package com.invenplay.demo.BD;

/**
 * Resultado de buscar un código de barras en el inventario o en una fuente externa.
 */
public class ResultadoBarcodeDto {

    private boolean disponible = true;
    private boolean encontrado = false;
    private String origen = "ninguno";
    private ProductoSugeridoDto sugerencia;
    private String mensaje;

    public ResultadoBarcodeDto() {
    }

    public boolean isDisponible() {
        return disponible;
    }

    public void setDisponible(boolean disponible) {
        this.disponible = disponible;
    }

    public boolean isEncontrado() {
        return encontrado;
    }

    public void setEncontrado(boolean encontrado) {
        this.encontrado = encontrado;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public ProductoSugeridoDto getSugerencia() {
        return sugerencia;
    }

    public void setSugerencia(ProductoSugeridoDto sugerencia) {
        this.sugerencia = sugerencia;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }
}
