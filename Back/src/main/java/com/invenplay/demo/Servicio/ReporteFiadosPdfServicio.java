package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.FiadoDto;
import com.invenplay.demo.BD.FiadoResumenDto;
import com.invenplay.demo.BD.FiadosDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.config.ZonaHoraria;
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
 * Reporte PDF de fiados: totales de deuda y detalle de cada deudor.
 */
@Service
public class ReporteFiadosPdfServicio {

    private static final float MARGEN = 40f;
    private static final float ANCHO = PDRectangle.A4.getWidth();
    private static final float ALTO = PDRectangle.A4.getHeight();
    private static final float CONTENIDO = ANCHO - (MARGEN * 2);

    private static final Color MORADO = new Color(0x4a1942);
    private static final Color ROJO = new Color(0xc70039);
    private static final Color VERDE = new Color(0x1e7e34);
    private static final Color TEXTO = new Color(0x2f2a2d);
    private static final Color GRIS = new Color(0x6c757d);
    private static final Color BORDE = new Color(0xe6dde2);
    private static final Color FONDO = new Color(0xfaf5f7);
    private static final Color BLANCO = Color.WHITE;

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final float[] COLUMNAS =
            { 46f, 120f, 82f, 82f, 52f, 45f, 45f, 43f };
    private static final String[] CABECERAS = {
            "Fecha", "Deudor", "Local", "Vendedor", "Vence",
            "Monto", "Saldo", "Estado"
    };

    private final ZonaHoraria zonaNegocio;

    public ReporteFiadosPdfServicio(ZonaHoraria zonaNegocio) {
        this.zonaNegocio = zonaNegocio;
    }

    public byte[] generar(FiadosDto datos, Usuario empresa) {
        try (PDDocument documento = new PDDocument();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            Lienzo lienzo = new Lienzo(documento);
            dibujar(documento, lienzo, datos, empresa);
            lienzo.cerrar();

            documento.save(salida);
            return salida.toByteArray();

        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo generar el PDF de fiados", error);
        }
    }

    private void dibujar(PDDocument documento, Lienzo lienzo,
                         FiadosDto datos, Usuario empresa) throws IOException {

        FiadoResumenDto resumen = datos.resumen();
        List<FiadoDto> fiados = datos.fiados();

        dibujarEncabezado(lienzo, empresa, true);
        dibujarResumen(lienzo, resumen);
        dibujarCabeceraTabla(lienzo);

        if (fiados.isEmpty()) {
            lienzo.texto("No hay fiados para este filtro.", MARGEN + 8,
                    lienzo.y - 18, lienzo.regular, 10, GRIS);
            lienzo.y -= 32;
        }

        int indice = 0;
        for (FiadoDto fiado : fiados) {
            if (lienzo.y < 78) {
                lienzo.cerrarPagina();
                lienzo.nuevaPagina();
                dibujarEncabezado(lienzo, empresa, false);
                dibujarCabeceraTabla(lienzo);
            }

            dibujarFila(lienzo, fiado, indice % 2 == 0);
            indice++;
        }

        lienzo.y -= 14;
        lienzo.texto("Generado el " + FORMATO_FECHA_HORA.format(
                        OffsetDateTime.now(zonaNegocio.zona())),
                MARGEN, lienzo.y, lienzo.regular, 8, GRIS);
    }

    private void dibujarEncabezado(Lienzo lienzo, Usuario empresa,
                                   boolean primera) throws IOException {
        float alto = primera ? 76f : 52f;
        lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, MORADO);

        lienzo.texto(empresa != null && empresa.getNombreEmpresa() != null
                        ? empresa.getNombreEmpresa()
                        : "InvenPlay",
                MARGEN + 14, lienzo.y - 22, lienzo.negrita, 15, BLANCO);

        String nit = empresa != null && empresa.getNit() != null
                ? "NIT " + empresa.getNit()
                : "InvenPlay";
        lienzo.texto(nit, MARGEN + 14, lienzo.y - 38,
                lienzo.regular, 9, new Color(0xf0dfe8));

        if (primera) {
            lienzo.texto("Reporte de fiados", MARGEN + 14, lienzo.y - 60,
                    lienzo.negrita, 11, BLANCO);
        }

        lienzo.texto("Cuentas por cobrar",
                ANCHO - MARGEN - 150, lienzo.y - 22,
                lienzo.negrita, 12, BLANCO);

        lienzo.y -= alto + 16;
    }

    private void dibujarResumen(Lienzo lienzo, FiadoResumenDto resumen)
            throws IOException {

        float alto = 52f;
        float ancho = (CONTENIDO - 12) / 2;

        lienzo.rect(MARGEN, lienzo.y - alto, ancho, alto, FONDO);
        lienzo.texto("PENDIENTE", MARGEN + 12, lienzo.y - 16,
                lienzo.negrita, 8, GRIS);
        lienzo.texto(resumen.pendientes() + " fiado(s)",
                MARGEN + 12, lienzo.y - 31, lienzo.negrita, 10, TEXTO);
        lienzo.texto(formatearMoneda(resumen.montoPendiente()),
                MARGEN + 12, lienzo.y - 45, lienzo.negrita, 11, ROJO);

        float x2 = MARGEN + ancho + 12;
        lienzo.rect(x2, lienzo.y - alto, ancho, alto, FONDO);
        lienzo.texto("PAGADO", x2 + 12, lienzo.y - 16,
                lienzo.negrita, 8, GRIS);
        lienzo.texto(resumen.pagados() + " fiado(s)",
                x2 + 12, lienzo.y - 31, lienzo.negrita, 10, TEXTO);
        lienzo.texto(formatearMoneda(resumen.montoPagado()),
                x2 + 12, lienzo.y - 45, lienzo.negrita, 11, VERDE);

        lienzo.y -= alto + 18;
    }

    private void dibujarCabeceraTabla(Lienzo lienzo) throws IOException {
        float alto = 20f;
        lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, FONDO);

        float x = MARGEN;
        for (int i = 0; i < COLUMNAS.length; i++) {
            lienzo.texto(CABECERAS[i], x + 5, lienzo.y - 14,
                    lienzo.negrita, 8, MORADO);
            x += COLUMNAS[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private void dibujarFila(Lienzo lienzo, FiadoDto fiado, boolean alterna)
            throws IOException {

        float alto = 24f;

        if (alterna) {
            lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, BLANCO);
        }

        String[] valores = {
                fecha(fiado.fecha()),
                fiado.deudorNombre() != null ? fiado.deudorNombre() : "—",
                fiado.local() != null ? fiado.local() : "—",
                fiado.vendedor() != null ? fiado.vendedor() : "—",
                fecha(fiado.fechaVencimiento()),
                formatearMoneda(fiado.monto()),
                formatearMoneda(fiado.saldo()),
                fiado.estado()
        };

        float x = MARGEN;
        for (int i = 0; i < COLUMNAS.length; i++) {
            PDFont fuente = i == 5 || i == 6 ? lienzo.negrita : lienzo.regular;
            Color color = i == 7
                    ? ("PAGADO".equalsIgnoreCase(fiado.estado()) ? VERDE : ROJO)
                    : TEXTO;

            String texto = recortar(valores[i] == null ? "—" : valores[i],
                    fuente, 8, COLUMNAS[i] - 10);

            lienzo.texto(texto, x + 5, lienzo.y - 15, fuente, 8, color);
            x += COLUMNAS[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private String fecha(OffsetDateTime valor) {
        if (valor == null) {
            return "—";
        }
        return FORMATO_FECHA.format(
                valor.atZoneSameInstant(zonaNegocio.zona()).toLocalDate());
    }

    private String formatearMoneda(BigDecimal valor) {
        BigDecimal monto = valor != null ? valor : BigDecimal.ZERO;
        NumberFormat formato = NumberFormat.getNumberInstance(new Locale("es", "CO"));
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(0);
        return "$" + formato.format(monto.setScale(0, RoundingMode.HALF_UP));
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
     * Pequeño lienzo que maneja página, corriente de contenido y salto de
     * página. Las coordenadas son desde arriba (y disminuye al bajar).
     */
    private static final class Lienzo {
        private final PDDocument documento;
        private final PDFont regular;
        private final PDFont negrita;
        private PDPageContentStream contenido;
        private float y;
        private int pagina = 0;

        Lienzo(PDDocument documento) throws IOException {
            this.documento = documento;
            this.regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            this.negrita = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            nuevaPagina();
        }

        void nuevaPagina() throws IOException {
            PDPage hoja = new PDPage(PDRectangle.A4);
            documento.addPage(hoja);
            contenido = new PDPageContentStream(documento, hoja);
            y = ALTO - MARGEN;
            pagina++;
        }

        void cerrarPagina() throws IOException {
            if (contenido == null) {
                return;
            }

            contenido.beginText();
            contenido.setFont(regular, 8);
            contenido.setNonStrokingColor(GRIS);
            contenido.newLineAtOffset(MARGEN, 24);
            contenido.showText("Página " + pagina);
            contenido.endText();
            contenido.close();
            contenido = null;
        }

        void cerrar() throws IOException {
            cerrarPagina();
        }

        void texto(String texto, float x, float y, PDFont fuente,
                   float tamano, Color color) throws IOException {
            contenido.beginText();
            contenido.setFont(fuente, tamano);
            contenido.setNonStrokingColor(color);
            contenido.newLineAtOffset(x, y);
            contenido.showText(texto == null ? "" : texto);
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
            contenido.setLineWidth(0.6f);
            contenido.moveTo(x1, y1);
            contenido.lineTo(x2, y2);
            contenido.stroke();
        }
    }
}
