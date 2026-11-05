package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CategoriaVentaDto;
import com.invenplay.demo.BD.ProductoVendidoDto;
import com.invenplay.demo.BD.ReporteVentasDto;
import com.invenplay.demo.BD.ResumenReporteDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.VentaDiaDto;
import com.invenplay.demo.config.ZonaHoraria;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Genera el reporte de ventas en PDF con la información que ya calcula
 * {@link ReporteServicio}: resumen, serie diaria, productos y categorías.
 * Se usa PDFBox con las fuentes estándar (Helvetica) para no depender de
 * archivos externos.
 */
@Service
public class ReportePdfServicio {

    private static final float MARGEN = 40f;
    private static final float ANCHO_PAGINA = PDRectangle.A4.getWidth();
    private static final float ALTO_PAGINA = PDRectangle.A4.getHeight();
    private static final float ANCHO_CONTENIDO = ANCHO_PAGINA - (MARGEN * 2);

    private static final Color MORADO = new Color(0x4a1942);
    private static final Color ROJO = new Color(0xc70039);
    private static final Color NARANJA = new Color(0xff6b35);
    private static final Color AMARILLO = new Color(0xffc300);
    private static final Color VERDE = new Color(0x1e7e34);
    private static final Color TEXTO = new Color(0x2f2a2d);
    private static final Color GRIS = new Color(0x6c757d);
    private static final Color BORDE = new Color(0xe6dde2);
    private static final Color FONDO = new Color(0xfaf5f7);
    private static final Color BLANCO = Color.WHITE;

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Zona del negocio: las fechas del PDF se calculan en hora de Colombia. */
    private final ZonaHoraria zonaNegocio;

    public ReportePdfServicio(ZonaHoraria zonaNegocio) {
        this.zonaNegocio = zonaNegocio;
    }

    /**
     * Construye el PDF y lo devuelve como arreglo de bytes.
     */
    public byte[] generar(ReporteVentasDto reporte, Usuario usuario) {
        try (PDDocument documento = new PDDocument();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            Lienzo lienzo = new Lienzo(documento);
            dibujar(documento, lienzo, reporte, usuario);
            lienzo.cerrar();
            dibujarPies(documento);

            documento.save(salida);
            return salida.toByteArray();

        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF del reporte", e);
        }
    }

    private void dibujar(PDDocument documento, Lienzo lienzo,
                         ReporteVentasDto reporte, Usuario usuario) throws IOException {

        ResumenReporteDto resumen = reporte.getResumen() != null
                ? reporte.getResumen()
                : new ResumenReporteDto();
        List<VentaDiaDto> serie = reporte.getSerieDiaria() != null
                ? reporte.getSerieDiaria()
                : new ArrayList<>();
        List<ProductoVendidoDto> productos = reporte.getProductos() != null
                ? reporte.getProductos()
                : new ArrayList<>();
        List<CategoriaVentaDto> categorias = reporte.getCategorias() != null
                ? reporte.getCategorias()
                : new ArrayList<>();

        int dias = resumen.getDias() > 0 ? resumen.getDias() : 30;
        LocalDate fechaFin = zonaNegocio.hoy();
        LocalDate fechaInicio = fechaFin.minusDays(dias - 1L);

        // ---------- Encabezado ----------
        lienzo.bloque(MARGEN, lienzo.y - 76, ANCHO_CONTENIDO, 76, MORADO);

        lienzo.texto("InvenPlay", MARGEN + 16, lienzo.y - 30, 20, true, BLANCO);
        lienzo.texto("Reporte de ventas", MARGEN + 16, lienzo.y - 50, 11, false,
                new Color(0xf3dbe6));
        lienzo.texto("Documento generado automáticamente", MARGEN + 16, lienzo.y - 64,
                8, false, new Color(0xe3c3d3));

        String empresa = texto(usuario != null ? usuario.getNombreEmpresa() : null,
                "Empresa sin nombre");
        String nit = texto(usuario != null ? usuario.getNit() : null, "Sin NIT");

        lienzo.textoDerecha(empresa, MARGEN + ANCHO_CONTENIDO - 16, lienzo.y - 30, 12, true,
                BLANCO);
        lienzo.textoDerecha("NIT " + nit, MARGEN + ANCHO_CONTENIDO - 16, lienzo.y - 46, 9,
                false, new Color(0xf3dbe6));
        lienzo.textoDerecha("Periodo: últimos " + dias + " días",
                MARGEN + ANCHO_CONTENIDO - 16, lienzo.y - 62, 9, false,
                new Color(0xf3dbe6));

        lienzo.y -= 92;

        // ---------- Datos del periodo ----------
        lienzo.texto("Del " + FORMATO_FECHA.format(fechaInicio)
                        + " al " + FORMATO_FECHA.format(fechaFin),
                MARGEN, lienzo.y, 8.5f, false, GRIS);
        lienzo.textoDerecha("Generado el " + FORMATO_FECHA_HORA.format(
                        LocalDateTime.now(zonaNegocio.zona())),
                MARGEN + ANCHO_CONTENIDO, lienzo.y, 8.5f, false, GRIS);

        lienzo.y -= 8;
        lienzo.lineaHorizontal(MARGEN, lienzo.y, ANCHO_CONTENIDO, BORDE);
        lienzo.y -= 26;

        // ---------- Tarjetas de indicadores ----------
        float separacion = 10f;
        float anchoTarjeta = (ANCHO_CONTENIDO - separacion * 3) / 4;

        String[][] tarjetas = {
                {"Ventas del periodo", numero(resumen.getVentasPeriodo()), "transacciones"},
                {"Ingresos del periodo", dinero(resumen.getIngresosPeriodo()), "COP"},
                {"Ganancia neta", dinero(resumen.getGananciaNeta()),
                        "margen " + porcentajeSimple(resumen.getMargenGanancia())},
                {"Unidades vendidas", cantidad(resumen.getUnidadesPeriodo()), "unidades"}
        };

        Color[] acentos = {MORADO, ROJO, VERDE, AMARILLO};

        for (int i = 0; i < tarjetas.length; i++) {
            float x = MARGEN + (anchoTarjeta + separacion) * i;
            lienzo.tarjeta(x, lienzo.y, anchoTarjeta, 56, acentos[i],
                    tarjetas[i][0], tarjetas[i][1], tarjetas[i][2]);
        }

        lienzo.y -= 74;

        // ---------- Totales históricos ----------
        lienzo.texto("Histórico de la empresa: "
                        + numero(resumen.getVentasTotales()) + " ventas · "
                        + dinero(resumen.getIngresosTotales()) + " COP · Hoy: "
                        + numero(resumen.getVentasHoy()) + " ventas ("
                        + dinero(resumen.getIngresosHoy()) + " COP)",
                MARGEN, lienzo.y, 8.5f, false, GRIS);

        lienzo.texto("Costo de la mercancía vendida: "
                        + dinero(resumen.getCostosPeriodo()) + " COP · Ganancia neta: "
                        + dinero(resumen.getGananciaNeta()) + " COP (margen "
                        + porcentajeSimple(resumen.getMargenGanancia()) + ")",
                MARGEN, lienzo.y - 12, 8.5f, false, GRIS);

        lienzo.y -= 38;

        // ---------- Serie diaria ----------
        lienzo.seccion("Ingresos por día", lienzo.y);
        lienzo.y -= 16;
        lienzo.grafico(serie, MARGEN, lienzo.y, ANCHO_CONTENIDO, 118);
        lienzo.y -= 138;

        // ---------- Productos ----------
        lienzo.seccion("Productos más vendidos", lienzo.y);
        lienzo.y -= 18;

        float[] anchosProductos = {ANCHO_CONTENIDO * 0.34f, ANCHO_CONTENIDO * 0.24f,
                ANCHO_CONTENIDO * 0.13f, ANCHO_CONTENIDO * 0.18f, ANCHO_CONTENIDO * 0.11f};

        List<String[]> filasProductos = new ArrayList<>();
        BigDecimal totalIngresos = resumen.getIngresosPeriodo() != null
                ? resumen.getIngresosPeriodo()
                : BigDecimal.ZERO;

        for (ProductoVendidoDto producto : productos) {
            filasProductos.add(new String[]{
                    texto(producto.getNombre(), "Producto"),
                    texto(producto.getCategoria(), "Sin categoría"),
                    cantidad(producto.getCantidad()),
                    dinero(producto.getIngresos()),
                    porcentaje(producto.getIngresos(), totalIngresos)
            });
        }

        lienzo.tabla(
                new String[]{"Producto", "Categoría", "Unidades", "Ingresos (COP)", "% del total"},
                anchosProductos, filasProductos, 2,
                "Sin ventas registradas en este periodo.");

        lienzo.y -= 22;

        // ---------- Categorías ----------
        lienzo.seccion("Distribución por categoría", lienzo.y);
        lienzo.y -= 18;

        float[] anchosCategorias = {ANCHO_CONTENIDO * 0.46f, ANCHO_CONTENIDO * 0.18f,
                ANCHO_CONTENIDO * 0.22f, ANCHO_CONTENIDO * 0.14f};

        List<String[]> filasCategorias = new ArrayList<>();
        for (CategoriaVentaDto categoria : categorias) {
            filasCategorias.add(new String[]{
                    texto(categoria.getCategoria(), "Sin categoría"),
                    cantidad(categoria.getCantidad()),
                    dinero(categoria.getIngresos()),
                    porcentaje(categoria.getIngresos(), totalIngresos)
            });
        }

        lienzo.tabla(
                new String[]{"Categoría", "Unidades", "Ingresos (COP)", "% del total"},
                anchosCategorias, filasCategorias, 1,
                "Sin categorías con ventas en este periodo.");
    }

    // ------------------------------------------------------------------
    // Formato de valores
    // ------------------------------------------------------------------

    private static String texto(String valor, String porDefecto) {
        return valor == null || valor.isBlank() ? porDefecto : valor;
    }

    private static String numero(long valor) {
        return String.format(Locale.ROOT, "%,d", valor).replace(',', '.');
    }

    private static String dinero(BigDecimal valor) {
        BigDecimal seguro = valor != null ? valor : BigDecimal.ZERO;
        String formateado = String.format(Locale.ROOT, "%,.2f", seguro);
        return formateado.replace(",", "#").replace(".", ",").replace("#", ".");
    }

    private static String cantidad(BigDecimal valor) {
        BigDecimal seguro = valor != null ? valor : BigDecimal.ZERO;
        return seguro.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private static String porcentaje(BigDecimal valor, BigDecimal total) {
        BigDecimal seguro = valor != null ? valor : BigDecimal.ZERO;
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return "0,0 %";
        }
        BigDecimal porcentaje = seguro.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
        return porcentaje.toPlainString().replace('.', ',') + " %";
    }

    private static String porcentajeSimple(BigDecimal valor) {
        BigDecimal seguro = valor != null ? valor : BigDecimal.ZERO;
        return seguro.toPlainString().replace('.', ',') + " %";
    }

    private static String compacto(BigDecimal valor) {
        if (valor == null) {
            return "0";
        }
        if (valor.abs().compareTo(BigDecimal.valueOf(1_000_000)) >= 0) {
            return valor.divide(BigDecimal.valueOf(1_000_000), 1, RoundingMode.HALF_UP)
                    .toPlainString().replace('.', ',') + " M";
        }
        if (valor.abs().compareTo(BigDecimal.valueOf(1_000)) >= 0) {
            return valor.divide(BigDecimal.valueOf(1_000), 1, RoundingMode.HALF_UP)
                    .toPlainString().replace('.', ',') + " mil";
        }
        return valor.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    // ------------------------------------------------------------------
    // Pie de página
    // ------------------------------------------------------------------

    private void dibujarPies(PDDocument documento) throws IOException {
        int total = documento.getNumberOfPages();

        for (int i = 0; i < total; i++) {
            PDPage pagina = documento.getPage(i);
            try (PDPageContentStream cs = new PDPageContentStream(
                    documento, pagina, PDPageContentStream.AppendMode.APPEND, true, true)) {

                PDFont fuente = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                String izquierda = "InvenPlay · Reporte de ventas";
                String derecha = "Página " + (i + 1) + " de " + total;

                cs.setStrokingColor(color(BORDE));
                cs.setLineWidth(0.6f);
                cs.moveTo(MARGEN, 34);
                cs.lineTo(MARGEN + ANCHO_CONTENIDO, 34);
                cs.stroke();

                cs.setNonStrokingColor(color(GRIS));
                cs.beginText();
                cs.setFont(fuente, 7.5f);
                cs.setTextMatrix(Matrix.getTranslateInstance(MARGEN, 22));
                cs.showText(izquierda);
                cs.endText();

                float ancho = fuente.getStringWidth(derecha) / 1000f * 7.5f;
                cs.beginText();
                cs.setFont(fuente, 7.5f);
                cs.setTextMatrix(Matrix.getTranslateInstance(
                        MARGEN + ANCHO_CONTENIDO - ancho, 22));
                cs.showText(derecha);
                cs.endText();
            }
        }
    }

    private static org.apache.pdfbox.pdmodel.graphics.color.PDColor color(Color color) {
        return new org.apache.pdfbox.pdmodel.graphics.color.PDColor(
                new float[]{color.getRed() / 255f, color.getGreen() / 255f,
                        color.getBlue() / 255f},
                org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB.INSTANCE);
    }

    // ------------------------------------------------------------------
    // Lienzo: controla páginas, cursor vertical y utilidades de dibujo
    // ------------------------------------------------------------------

    private static final class Lienzo {

        private final PDDocument documento;
        private final PDFont normal;
        private final PDFont negrita;
        private PDPageContentStream cs;
        private float y;

        Lienzo(PDDocument documento) throws IOException {
            this.documento = documento;
            this.normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            this.negrita = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            nuevaPagina();
        }

        void nuevaPagina() throws IOException {
            if (cs != null) {
                cs.close();
            }
            PDPage pagina = new PDPage(PDRectangle.A4);
            documento.addPage(pagina);
            cs = new PDPageContentStream(documento, pagina);
            y = ALTO_PAGINA - MARGEN;
        }

        void asegurar(float alto) throws IOException {
            if (y - alto < 48) {
                nuevaPagina();
            }
        }

        void cerrar() throws IOException {
            if (cs != null) {
                cs.close();
            }
        }

        void texto(String valor, float x, float baseY, float tamano,
                   boolean fuerte, Color color) throws IOException {
            PDFont fuente = fuerte ? negrita : normal;
            cs.setNonStrokingColor(color(color));
            cs.beginText();
            cs.setFont(fuente, tamano);
            cs.setTextMatrix(Matrix.getTranslateInstance(x, baseY));
            cs.showText(limpiar(valor));
            cs.endText();
        }

        void textoDerecha(String valor, float derecha, float baseY, float tamano,
                          boolean fuerte, Color color) throws IOException {
            PDFont fuente = fuerte ? negrita : normal;
            float ancho = anchoTexto(valor, fuente, tamano);
            texto(valor, derecha - ancho, baseY, tamano, fuerte, color);
        }

        void bloque(float x, float yInferior, float ancho, float alto, Color color)
                throws IOException {
            cs.setNonStrokingColor(color(color));
            cs.addRect(x, yInferior, ancho, alto);
            cs.fill();
        }

        void lineaHorizontal(float x, float y, float ancho, Color color) throws IOException {
            cs.setStrokingColor(color(color));
            cs.setLineWidth(0.7f);
            cs.moveTo(x, y);
            cs.lineTo(x + ancho, y);
            cs.stroke();
        }

        void tarjeta(float x, float baseY, float ancho, float alto, Color acento,
                     String etiqueta, String valor, String detalle) throws IOException {

            bloque(x, baseY - alto, ancho, alto, FONDO);
            bloque(x, baseY - alto, ancho, 3, acento);

            texto(etiqueta, x + 8, baseY - 14, 7.2f, false, GRIS);
            texto(valor, x + 8, baseY - 32, 13, true, MORADO);
            texto(detalle, x + 8, baseY - 45, 6.8f, false, GRIS);
        }

        void seccion(String titulo, float baseY) throws IOException {
            bloque(MARGEN, baseY - 2, 3, 12, ROJO);
            texto(titulo, MARGEN + 9, baseY, 11, true, MORADO);
        }

        void grafico(List<VentaDiaDto> serie, float x, float baseY,
                     float ancho, float alto) throws IOException {

            asegurar(alto + 20);

            bloque(x, baseY - alto, ancho, alto, new Color(0xfcfafb));
            cs.setStrokingColor(color(BORDE));
            cs.setLineWidth(0.6f);
            cs.addRect(x, baseY - alto, ancho, alto);
            cs.stroke();

            if (serie.isEmpty()) {
                texto("Sin datos para el periodo seleccionado.", x + 10, baseY - alto / 2,
                        8, false, GRIS);
                return;
            }

            BigDecimal maximo = BigDecimal.ZERO;
            for (VentaDiaDto dia : serie) {
                if (dia.getIngresos() != null && dia.getIngresos().compareTo(maximo) > 0) {
                    maximo = dia.getIngresos();
                }
            }

            float izquierda = x + 44;
            float derecha = x + ancho - 10;
            float base = baseY - alto + 26;
            float techo = baseY - 14;
            float altoBarras = techo - base;

            // Líneas guía y etiquetas del eje
            for (int i = 0; i <= 3; i++) {
                float proporcion = i / 3f;
                float lineaY = base + altoBarras * proporcion;
                cs.setStrokingColor(color(i == 0 ? BORDE : new Color(0xf0e9ec)));
                cs.setLineWidth(0.5f);
                cs.moveTo(izquierda, lineaY);
                cs.lineTo(derecha, lineaY);
                cs.stroke();

                BigDecimal valor = maximo.multiply(BigDecimal.valueOf(proporcion));
                textoDerecha(compacto(valor), izquierda - 6, lineaY - 2.5f, 6.5f,
                        false, GRIS);
            }

            if (maximo.compareTo(BigDecimal.ZERO) <= 0) {
                texto("Sin ventas registradas en el periodo.", izquierda + 8,
                        base + altoBarras / 2, 8, false, GRIS);
                return;
            }

            int cantidad = serie.size();
            float espacio = cantidad > 60 ? 1f : 2f;
            float anchoBarra = Math.max(1.2f,
                    (derecha - izquierda - espacio * (cantidad - 1)) / cantidad);

            int pasoEtiqueta = Math.max(1, (int) Math.ceil(cantidad / 9.0));
            int ultimaEtiqueta = -100;

            for (int i = 0; i < cantidad; i++) {
                VentaDiaDto dia = serie.get(i);
                BigDecimal ingresos = dia.getIngresos() != null
                        ? dia.getIngresos()
                        : BigDecimal.ZERO;

                float proporcion = ingresos.floatValue() / maximo.floatValue();
                float alturaBarra = Math.max(0.8f, altoBarras * proporcion);
                float barraX = izquierda + i * (anchoBarra + espacio);

                Color relleno = ingresos.compareTo(BigDecimal.ZERO) > 0
                        ? (i % 2 == 0 ? ROJO : NARANJA)
                        : new Color(0xeee4e8);

                bloque(barraX, base, anchoBarra, alturaBarra, relleno);

                if (i % pasoEtiqueta == 0 || i == cantidad - 1) {
                    String etiqueta = dia.getFecha() != null
                            ? dia.getFecha().format(DateTimeFormatter.ofPattern("dd/MM"))
                            : "";
                    if (i - ultimaEtiqueta >= 2) {
                        float anchoEtiqueta = anchoTexto(etiqueta, normal, 6.2f);
                        texto(etiqueta, barraX + (anchoBarra - anchoEtiqueta) / 2,
                                base - 10, 6.2f, false, GRIS);
                        ultimaEtiqueta = i;
                    }
                }
            }
        }

        void tabla(String[] cabeceras, float[] anchos, List<String[]> filas,
                   int desdeDerecha, String mensajeVacio) throws IOException {

            asegurar(26);

            float inicioX = MARGEN;
            float altoCabecera = 18;

            bloque(inicioX, y - altoCabecera, ANCHO_CONTENIDO, altoCabecera, MORADO);
            float x = inicioX;
            for (int i = 0; i < cabeceras.length; i++) {
                if (i >= desdeDerecha) {
                    float anchoTexto = anchoTexto(cabeceras[i], negrita, 7.6f);
                    texto(cabeceras[i], x + anchos[i] - anchoTexto - 6, y - 12, 7.6f,
                            true, BLANCO);
                } else {
                    texto(cabeceras[i], x + 6, y - 12, 7.6f, true, BLANCO);
                }
                x += anchos[i];
            }
            y -= altoCabecera;

            if (filas.isEmpty()) {
                asegurar(24);
                bloque(inicioX, y - 24, ANCHO_CONTENIDO, 24, FONDO);
                texto(mensajeVacio, inicioX + 8, y - 15, 8, false, GRIS);
                y -= 24;
                return;
            }

            for (int fila = 0; fila < filas.size(); fila++) {
                if (y - 18 < 48) {
                    nuevaPagina();
                    bloque(inicioX, y - altoCabecera, ANCHO_CONTENIDO, altoCabecera, MORADO);
                    float xc = inicioX;
                    for (int i = 0; i < cabeceras.length; i++) {
                        if (i >= desdeDerecha) {
                            float anchoTexto = anchoTexto(cabeceras[i], negrita, 7.6f);
                            texto(cabeceras[i], xc + anchos[i] - anchoTexto - 6, y - 12,
                                    7.6f, true, BLANCO);
                        } else {
                            texto(cabeceras[i], xc + 6, y - 12, 7.6f, true, BLANCO);
                        }
                        xc += anchos[i];
                    }
                    y -= altoCabecera;
                }

                float altoFila = 17;
                if (fila % 2 == 1) {
                    bloque(inicioX, y - altoFila, ANCHO_CONTENIDO, altoFila,
                            new Color(0xfbf7f9));
                }

                float xf = inicioX;
                String[] datos = filas.get(fila);
                for (int i = 0; i < datos.length && i < anchos.length; i++) {
                    String valor = datos[i] != null ? datos[i] : "";
                    if (i >= desdeDerecha) {
                        float anchoTexto = anchoTexto(valor, normal, 8f);
                        texto(valor, xf + anchos[i] - anchoTexto - 6, y - 11.5f, 8f,
                                false, TEXTO);
                    } else {
                        texto(recortar(valor, anchos[i] - 12, normal, 8f),
                                xf + 6, y - 11.5f, 8f, false, TEXTO);
                    }
                    xf += anchos[i];
                }

                cs.setStrokingColor(color(BORDE));
                cs.setLineWidth(0.4f);
                cs.moveTo(inicioX, y - altoFila);
                cs.lineTo(inicioX + ANCHO_CONTENIDO, y - altoFila);
                cs.stroke();

                y -= altoFila;
            }
        }

        private String recortar(String valor, float ancho, PDFont fuente, float tamano)
                throws IOException {
            String limpio = limpiar(valor);
            if (anchoTexto(limpio, fuente, tamano) <= ancho) {
                return limpio;
            }
            String sufijo = "...";
            float anchoSufijo = anchoTexto(sufijo, fuente, tamano);
            StringBuilder resultado = new StringBuilder();

            for (char caracter : limpio.toCharArray()) {
                String prueba = resultado.toString() + caracter;
                if (anchoTexto(prueba, fuente, tamano) + anchoSufijo > ancho) {
                    break;
                }
                resultado.append(caracter);
            }

            return resultado + sufijo;
        }

        private float anchoTexto(String valor, PDFont fuente, float tamano)
                throws IOException {
            return fuente.getStringWidth(limpiar(valor)) / 1000f * tamano;
        }

        private String limpiar(String valor) {
            if (valor == null) {
                return "";
            }

            String base = valor
                    .replace('\u2018', '\'').replace('\u2019', '\'')
                    .replace('\u201c', '"').replace('\u201d', '"')
                    .replace('\u2013', '-').replace('\u2014', '-')
                    .replace('\u2026', '.')
                    .replace("\n", " ").replace("\r", " ");

            // Helvetica usa WinAnsi: cualquier carácter fuera de Latin-1 se
            // sustituye para que showText nunca falle con datos del usuario.
            StringBuilder limpio = new StringBuilder(base.length());
            for (int i = 0; i < base.length(); i++) {
                char caracter = base.charAt(i);
                limpio.append(caracter >= 32 && caracter <= 255 ? caracter : '?');
            }
            return limpio.toString();
        }
    }
}
