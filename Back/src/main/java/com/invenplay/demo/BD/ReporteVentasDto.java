package com.invenplay.demo.BD;

import java.util.List;

/**
 * Reporte completo de ventas: totales, serie diaria, productos y categorías.
 */
public class ReporteVentasDto {

    private ResumenReporteDto resumen;
    private List<VentaDiaDto> serieDiaria;
    private List<ProductoVendidoDto> productos;
    private List<CategoriaVentaDto> categorias;

    public ReporteVentasDto() {
    }

    public ReporteVentasDto(ResumenReporteDto resumen, List<VentaDiaDto> serieDiaria,
                            List<ProductoVendidoDto> productos,
                            List<CategoriaVentaDto> categorias) {
        this.resumen = resumen;
        this.serieDiaria = serieDiaria;
        this.productos = productos;
        this.categorias = categorias;
    }

    public ResumenReporteDto getResumen() {
        return resumen;
    }

    public void setResumen(ResumenReporteDto resumen) {
        this.resumen = resumen;
    }

    public List<VentaDiaDto> getSerieDiaria() {
        return serieDiaria;
    }

    public void setSerieDiaria(List<VentaDiaDto> serieDiaria) {
        this.serieDiaria = serieDiaria;
    }

    public List<ProductoVendidoDto> getProductos() {
        return productos;
    }

    public void setProductos(List<ProductoVendidoDto> productos) {
        this.productos = productos;
    }

    public List<CategoriaVentaDto> getCategorias() {
        return categorias;
    }

    public void setCategorias(List<CategoriaVentaDto> categorias) {
        this.categorias = categorias;
    }
}
