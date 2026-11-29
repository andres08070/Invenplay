package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.CajaSesionDto;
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
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Reporte comparativo de cierres de caja: una fila por cierre con lo
 * esperado, lo contado y la diferencia en físico y digital.
 */
@Service
public class ReporteCierresPdfServicio {

    private static final float MARGEN = 30f;
    private static final float ANCHO = PDRectangle.A4.getHeight();
    private static final float ALTO = PDRectangle.A4.getWidth();
    private static final float CONTENIDO = ANCHO - (MARGEN * 2);

    private static final Color MORADO = new Color(0x4a1942);
    private static final Color ROJO = new Color(0xc70039);
    private static final Color VERDE = new Color(0x1e7e34);
    private static final Color TEXTO = new Color(0x2f2a2d);
    private static final Color GRIS = new Color(0x6c757d);
    private static final Color BORDE = new Color(0xe6dde2);
    private static final Color FONDO = new Color(0xfaf5f7);
    private static final Color BLANCO = Color.WHITE;

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm");

    private static final float[] COLUMNAS = {
            52f, 100f, 55f, 55f, 62f, 62f, 55f, 62f, 62f, 55f, 162f
    };

    private static final String[] CABECERAS = {
            "Fecha", "Local", "Apertura", "Cierre",
            "Esp. físico", "Cont. físico", "Dif. físico",
            "Esp. digital", "Cont. digital", "Dif. digital",
            "Notas"
    };

    public byte[] generar(List<CajaSesionDto> cierres, Usuario empresa,
                          LocalDate desde, LocalDate hasta) {
        try (PDDocument documento = new PDDocument();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            Lienzo lienzo = new Lienzo(documento);
            dibujar(documento, lienzo, cierres, empresa, desde, hasta);
            lienzo.cerrar();

            documento.save(salida);
            return salida.toByteArray();

        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo generar el reporte de cierres", error);
        }
    }

    private void dibujar(PDDocument documento, Lienzo lienzo,
                         List<CajaSesionDto> cierres, Usuario empresa,
                         LocalDate desde, LocalDate hasta) throws IOException {

        dibujarEncabezado(lienzo, empresa, desde, hasta);
        dibujarResumen(lienzo, cierres);
        dibujarCabeceraTabla(lienzo);

        if (cierres.isEmpty()) {
            lienzo.texto("No hay cierres de caja en este periodo.",
                    MARGEN + 8, lienzo.y - 18, lienzo.regular, 10, GRIS);
            lienzo.y -= 34;
        }

        int indice = 0;
        for (CajaSesionDto cierre : cierres) {
            if (lienzo.y < 70) {
                lienzo.cerrarPagina();
                lienzo.nuevaPagina();
                dibujarEncabezado(lienzo, empresa, desde, hasta);
                dibujarCabeceraTabla(lienzo);
            }

            dibujarFila(lienzo, cierre, indice % 2 == 0);
            indice++;
        }

        lienzo.y -= 12;
        lienzo.texto("Generado el " + FECHA.format(LocalDate.now())
                        + " · InvenPlay",
                MARGEN, lienzo.y, lienzo.regular, 8, GRIS);
    }

    private void dibujarEncabezado(Lienzo lienzo, Usuario empresa,
                                   LocalDate desde, LocalDate hasta)
            throws IOException {

        float alto = 64f;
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
        lienzo.texto("Reporte de cierres de caja",
                MARGEN + 14, lienzo.y - 54,
                lienzo.negrita, 10, BLANCO);

        lienzo.texto(FECHA.format(desde) + " - " + FECHA.format(hasta),
                ANCHO - MARGEN - 170, lienzo.y - 30,
                lienzo.negrita, 10, BLANCO);

        lienzo.y -= alto + 14;
    }

    private void dibujarResumen(Lienzo lienzo, List<CajaSesionDto> cierres)
            throws IOException {

        BigDecimal difFisico = BigDecimal.ZERO;
        BigDecimal difDigital = BigDecimal.ZERO;
        int faltantes = 0;

        for (CajaSesionDto cierre : cierres) {
            BigDecimal f = valor(cierre.diferenciaFisico());
            BigDecimal d = valor(cierre.diferenciaDigital());
            difFisico = difFisico.add(f);
            difDigital = difDigital.add(d);

            if (f.compareTo(BigDecimal.ZERO) < 0
                    || d.compareTo(BigDecimal.ZERO) < 0) {
                faltantes++;
            }
        }

        float alto = 44f;
        float ancho = (CONTENIDO - 24) / 4;

        tarjeta(lienzo, MARGEN, alto, ancho,
                "CIERRES", String.valueOf(cierres.size()), MORADO);
        tarjeta(lienzo, MARGEN + ancho + 8, alto, ancho,
                "CON FALTANTE", String.valueOf(faltantes), ROJO);
        tarjeta(lienzo, MARGEN + (ancho + 8) * 2, alto, ancho,
                "DIF. FÍSICA", moneda(difFisico),
                difFisico.compareTo(BigDecimal.ZERO) < 0 ? ROJO : VERDE);
        tarjeta(lienzo, MARGEN + (ancho + 8) * 3, alto, ancho,
                "DIF. DIGITAL", moneda(difDigital),
                difDigital.compareTo(BigDecimal.ZERO) < 0 ? ROJO : VERDE);

        lienzo.y -= alto + 16;
    }

    private void tarjeta(Lienzo lienzo, float x, float alto, float ancho,
                         String etiqueta, String valor, Color color)
            throws IOException {

        lienzo.rect(x, lienzo.y - alto, ancho, alto, FONDO);
        lienzo.texto(etiqueta, x + 10, lienzo.y - 14,
                lienzo.negrita, 8, GRIS);
        lienzo.texto(valor, x + 10, lienzo.y - 32,
                lienzo.negrita, 12, color);
    }

    private void dibujarCabeceraTabla(Lienzo lienzo) throws IOException {
        float alto = 22f;
        lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, FONDO);

        float x = MARGEN;
        for (int i = 0; i < COLUMNAS.length; i++) {
            lienzo.texto(CABECERAS[i], x + 4, lienzo.y - 15,
                    lienzo.negrita, 7, MORADO);
            x += COLUMNAS[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private void dibujarFila(Lienzo lienzo, CajaSesionDto cierre,
                             boolean alterna) throws IOException {

        float alto = 24f;

        if (alterna) {
            lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, BLANCO);
        }

        String[] valores = {
                fecha(cierre.fechaCierre()),
                valor(cierre.local()),
                hora(cierre.fechaApertura()),
                hora(cierre.fechaCierre()),
                moneda(cierre.esperadoFisico()),
                moneda(cierre.contadoFisico()),
                moneda(cierre.diferenciaFisico()),
                moneda(cierre.esperadoDigital()),
                moneda(cierre.contadoDigital()),
                moneda(cierre.diferenciaDigital()),
                cierre.notas() != null ? cierre.notas() : "—"
        };

        float x = MARGEN;
        for (int i = 0; i < COLUMNAS.length; i++) {
            boolean esDiferencia = i == 6 || i == 9;
            PDFont fuente = esDiferencia ? lienzo.negrita : lienzo.regular;
            Color color = TEXTO;

            if (esDiferencia) {
                BigDecimal diferencia = i == 6
                        ? valor(cierre.diferenciaFisico())
                        : valor(cierre.diferenciaDigital());
                color = diferencia.compareTo(BigDecimal.ZERO) < 0
                        ? ROJO
                        : (diferencia.compareTo(BigDecimal.ZERO) > 0
                                ? VERDE
                                : GRIS);
            }

            String texto = recortar(valores[i] == null ? "—" : valores[i],
                    fuente, 7, COLUMNAS[i] - 8);

            lienzo.texto(texto, x + 4, lienzo.y - 15, fuente, 7, color);
            x += COLUMNAS[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private String fecha(OffsetDateTime valor) {
        return valor == null ? "—" : FECHA.format(valor.toLocalDate());
    }

    private String hora(OffsetDateTime valor) {
        return valor == null ? "—" : HORA.format(valor.toLocalTime());
    }

    private String moneda(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(
                new Locale("es", "CO"));
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(0);
        BigDecimal monto = valor != null ? valor : BigDecimal.ZERO;
        return "$" + formato.format(monto.setScale(0, RoundingMode.HALF_UP));
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private String valor(String valor) {
        return valor != null && !valor.isBlank() ? valor : "—";
    }

    private String recortar(String texto, PDFont fuente, float tamano,
                            float anchoMaximo) throws IOException {
        if (texto == null) {
            return "";
        }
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

    /**
     * Maneja la página y el flujo de contenido del reporte.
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
            nuevaPagina();
        }

        void nuevaPagina() throws IOException {
            pagina = new PDPage(new PDRectangle(ANCHO, ALTO));
            documento.addPage(pagina);

            if (contenido != null) {
                contenido.close();
            }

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

        void cerrarPagina() throws IOException {
            contenido.beginText();
            contenido.setFont(regular, 7);
            contenido.setNonStrokingColor(GRIS);
            contenido.newLineAtOffset(MARGEN, 18);
            contenido.showText("InvenPlay · Reporte de cierres de caja");
            contenido.endText();
            contenido.close();
            contenido = null;
        }

        void cerrar() throws IOException {
            if (contenido != null) {
                cerrarPagina();
            }
        }
    }
}
