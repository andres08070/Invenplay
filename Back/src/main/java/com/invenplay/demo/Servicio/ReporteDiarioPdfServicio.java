package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CategoriaVentaDto;
import com.invenplay.demo.BD.ProductoVendidoDto;
import com.invenplay.demo.BD.ReporteVentasDto;
import com.invenplay.demo.BD.ResumenReporteDto;
import com.invenplay.demo.BD.Usuario;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Reporte diario de ventas: totales del día, productos y categorías. Está
 * pensado para imprimirse o guardarse al cerrar la jornada.
 */
@Service
public class ReporteDiarioPdfServicio {

    private static final float MARGEN = 40f;
    private static final float ANCHO = PDRectangle.A4.getWidth();
    private static final float ALTO = PDRectangle.A4.getHeight();
    private static final float CONTENIDO = ANCHO - (MARGEN * 2);

    private static final Color MORADO = new Color(0x4a1942);
    private static final Color VERDE = new Color(0x1e7e34);
    private static final Color TEXTO = new Color(0x2f2a2d);
    private static final Color GRIS = new Color(0x6c757d);
    private static final Color BORDE = new Color(0xe6dde2);
    private static final Color FONDO = new Color(0xfaf5f7);
    private static final Color BLANCO = Color.WHITE;

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public byte[] generar(ReporteVentasDto reporte, Usuario empresa,
                          LocalDate fecha) {
        try (PDDocument documento = new PDDocument();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            Lienzo lienzo = new Lienzo(documento);
            dibujar(lienzo, reporte, empresa, fecha);
            lienzo.cerrar();

            documento.save(salida);
            return salida.toByteArray();

        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo generar el reporte diario", error);
        }
    }

    private void dibujar(Lienzo lienzo, ReporteVentasDto reporte,
                         Usuario empresa, LocalDate fecha)
            throws IOException {

        ResumenReporteDto resumen = reporte.getResumen() != null
                ? reporte.getResumen()
                : new ResumenReporteDto();
        List<ProductoVendidoDto> productos = reporte.getProductos() != null
                ? reporte.getProductos()
                : List.of();
        List<CategoriaVentaDto> categorias = reporte.getCategorias() != null
                ? reporte.getCategorias()
                : List.of();

        dibujarEncabezado(lienzo, empresa, fecha);
        dibujarResumen(lienzo, resumen);
        dibujarProductos(lienzo, productos);
        dibujarCategorias(lienzo, categorias);

        lienzo.y -= 10;
        lienzo.texto("Reporte generado por InvenPlay · Documento informativo",
                MARGEN, lienzo.y, lienzo.regular, 8, GRIS);
    }

    private void dibujarEncabezado(Lienzo lienzo, Usuario empresa,
                                   LocalDate fecha) throws IOException {
        float alto = 68f;
        lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, MORADO);

        String nombre = empresa != null && empresa.getNombreEmpresa() != null
                ? empresa.getNombreEmpresa()
                : "InvenPlay";
        String nit = empresa != null && empresa.getNit() != null
                ? "NIT " + empresa.getNit()
                : "InvenPlay";

        lienzo.texto(nombre, MARGEN + 14, lienzo.y - 22,
                lienzo.negrita, 15, BLANCO);
        lienzo.texto(nit, MARGEN + 14, lienzo.y - 38,
                lienzo.regular, 9, new Color(0xf0dfe8));
        lienzo.texto("Reporte diario de ventas", MARGEN + 14,
                lienzo.y - 56, lienzo.negrita, 10, BLANCO);
        lienzo.texto(FECHA.format(fecha),
                ANCHO - MARGEN - 90, lienzo.y - 34,
                lienzo.negrita, 12, BLANCO);

        lienzo.y -= alto + 14;
    }

    private void dibujarResumen(Lienzo lienzo, ResumenReporteDto resumen)
            throws IOException {

        long ventas = resumen.getVentasPeriodo();
        BigDecimal ingresos = valor(resumen.getIngresosPeriodo());
        BigDecimal ganancia = valor(resumen.getGananciaNeta());
        BigDecimal ticket = ventas > 0
                ? ingresos.divide(BigDecimal.valueOf(ventas), 2,
                        RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        float alto = 52f;
        float ancho = (CONTENIDO - 24) / 4;

        tarjeta(lienzo, MARGEN, alto, ancho,
                "VENTAS", String.valueOf(ventas), MORADO);
        tarjeta(lienzo, MARGEN + ancho + 8, alto, ancho,
                "INGRESOS", moneda(ingresos), VERDE);
        tarjeta(lienzo, MARGEN + (ancho + 8) * 2, alto, ancho,
                "GANANCIA", moneda(ganancia), VERDE);
        tarjeta(lienzo, MARGEN + (ancho + 8) * 3, alto, ancho,
                "TICKET PROM.", moneda(ticket), MORADO);

        lienzo.y -= alto + 8;
        lienzo.texto("Unidades vendidas: " + cantidad(resumen.getUnidadesPeriodo())
                        + "   ·   Margen: " + porcentaje(resumen.getMargenGanancia()),
                MARGEN, lienzo.y, lienzo.regular, 9, GRIS);
        lienzo.y -= 18;
    }

    private void tarjeta(Lienzo lienzo, float x, float alto, float ancho,
                         String etiqueta, String valor, Color color)
            throws IOException {
        lienzo.rect(x, lienzo.y - alto, ancho, alto, FONDO);
        lienzo.texto(etiqueta, x + 10, lienzo.y - 15,
                lienzo.negrita, 8, GRIS);
        lienzo.texto(valor, x + 10, lienzo.y - 35,
                lienzo.negrita, 10, color);
    }

    private void dibujarProductos(Lienzo lienzo,
                                  List<ProductoVendidoDto> productos)
            throws IOException {

        lienzo.texto("Productos vendidos", MARGEN, lienzo.y,
                lienzo.negrita, 12, MORADO);
        lienzo.y -= 8;
        tablaCabecera(lienzo,
                new String[]{"Producto", "Categoría", "Cantidad", "Ingresos"},
                new float[]{245f, 110f, 65f, 95f});

        if (productos.isEmpty()) {
            lienzo.texto("Sin ventas registradas para este día.",
                    MARGEN + 8, lienzo.y - 18, lienzo.regular, 10, GRIS);
            lienzo.y -= 32;
            return;
        }

        int limite = Math.min(productos.size(), 12);
        for (int i = 0; i < limite; i++) {
            ProductoVendidoDto producto = productos.get(i);
            fila(lienzo,
                    new String[]{
                            producto.getNombre(),
                            producto.getCategoria(),
                            cantidad(producto.getCantidad()),
                            moneda(producto.getIngresos())
                    },
                    new float[]{245f, 110f, 65f, 95f},
                    8);
        }

        if (productos.size() > limite) {
            lienzo.texto("y " + (productos.size() - limite) + " productos más...",
                    MARGEN + 8, lienzo.y - 12, lienzo.regular, 8, GRIS);
            lienzo.y -= 18;
        }

        lienzo.y -= 10;
    }

    private void dibujarCategorias(Lienzo lienzo,
                                   List<CategoriaVentaDto> categorias)
            throws IOException {

        lienzo.texto("Ventas por categoría", MARGEN, lienzo.y,
                lienzo.negrita, 12, MORADO);
        lienzo.y -= 8;
        tablaCabecera(lienzo,
                new String[]{"Categoría", "Cantidad", "Ingresos"},
                new float[]{255f, 110f, 150f});

        if (categorias.isEmpty()) {
            lienzo.texto("Sin categorías para este día.",
                    MARGEN + 8, lienzo.y - 18, lienzo.regular, 10, GRIS);
            lienzo.y -= 32;
            return;
        }

        int limite = Math.min(categorias.size(), 8);
        for (int i = 0; i < limite; i++) {
            CategoriaVentaDto categoria = categorias.get(i);
            fila(lienzo,
                    new String[]{
                            categoria.getCategoria(),
                            cantidad(categoria.getCantidad()),
                            moneda(categoria.getIngresos())
                    },
                    new float[]{255f, 110f, 150f},
                    8);
        }
    }

    private void tablaCabecera(Lienzo lienzo, String[] cabeceras,
                               float[] anchos) throws IOException {
        float alto = 20f;
        lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, FONDO);

        float x = MARGEN;
        for (int i = 0; i < anchos.length; i++) {
            lienzo.texto(cabeceras[i], x + 5, lienzo.y - 14,
                    lienzo.negrita, 8, MORADO);
            x += anchos[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private void fila(Lienzo lienzo, String[] valores, float[] anchos,
                      float tamano) throws IOException {
        float alto = 19f;
        float x = MARGEN;

        for (int i = 0; i < anchos.length; i++) {
            String texto = valores[i] != null ? valores[i] : "—";
            lienzo.texto(recortar(texto, lienzo.regular, tamano,
                            anchos[i] - 10),
                    x + 5, lienzo.y - 13, lienzo.regular, tamano, TEXTO);
            x += anchos[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private String recortar(String texto, PDFont fuente, float tamano,
                            float anchoMaximo) throws IOException {
        if (fuente.getStringWidth(texto) / 1000 * tamano <= anchoMaximo) {
            return texto;
        }

        String recortado = texto;
        while (recortado.length() > 1
                && fuente.getStringWidth(recortado + "...") / 1000 * tamano
                        > anchoMaximo) {
            recortado = recortado.substring(0, recortado.length() - 1);
        }

        return recortado + "...";
    }

    private String moneda(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(
                new Locale("es", "CO"));
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        return "$" + formato.format(valor(valor).setScale(2,
                RoundingMode.HALF_UP));
    }

    private String cantidad(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(
                new Locale("es", "CO"));
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(2);
        return formato.format(valor(valor));
    }

    private String porcentaje(BigDecimal valor) {
        return valor(valor).setScale(1, RoundingMode.HALF_UP) + "%";
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    /**
     * Lienzo sencillo para el reporte diario.
     */
    private static final class Lienzo {

        private final PDDocument documento;
        private PDPage pagina;
        private PDPageContentStream contenido;
        private float y;

        private final PDFont regular = new PDType1Font(
                Standard14Fonts.FontName.HELVETICA);
        private final PDFont negrita = new PDType1Font(
                Standard14Fonts.FontName.HELVETICA_BOLD);

        Lienzo(PDDocument documento) throws IOException {
            this.documento = documento;
            pagina = new PDPage(new PDRectangle(ANCHO, ALTO));
            documento.addPage(pagina);
            contenido = new PDPageContentStream(documento, pagina);
            y = ALTO - MARGEN;
        }

        void texto(String texto, float x, float y, PDFont fuente,
                   float tamano, Color color) throws IOException {
            contenido.beginText();
            contenido.setFont(fuente, tamano);
            contenido.setNonStrokingColor(color);
            contenido.newLineAtOffset(x, y);
            contenido.showText(texto);
            contenido.endText();
        }

        void rect(float x, float y, float ancho, float alto, Color color)
                throws IOException {
            contenido.setNonStrokingColor(color);
            contenido.addRect(x, y, ancho, alto);
            contenido.fill();
        }

        void linea(float x1, float y1, float x2, float y2, Color color)
                throws IOException {
            contenido.setStrokingColor(color);
            contenido.setLineWidth(0.5f);
            contenido.moveTo(x1, y1);
            contenido.lineTo(x2, y2);
            contenido.stroke();
        }

        void cerrar() throws IOException {
            contenido.close();
        }
    }
}
