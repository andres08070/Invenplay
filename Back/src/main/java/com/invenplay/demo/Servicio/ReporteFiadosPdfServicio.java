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
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reporte PDF de fiados en hoja horizontal. Usa columnas amplias y ajusta el
 * texto de cada celda para que nombres, documentos, teléfonos y notas no se
 * corten.
 */
@Service
public class ReporteFiadosPdfServicio {

    private static final float ANCHO = PDRectangle.A4.getHeight();
    private static final float ALTO = PDRectangle.A4.getWidth();
    private static final float MARGEN = 30f;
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

    private static final float[] COLUMNAS = {
            50f, 115f, 70f, 70f, 85f, 85f,
            50f, 45f, 45f, 45f, 47f, 75f
    };

    private static final String[] CABECERAS = {
            "Fecha", "Cliente", "Documento", "Teléfono", "Local", "Vendedor",
            "Vence", "Monto", "Abonado", "Saldo", "Estado", "Nota"
    };

    private static final float TAMANO = 7.5f;
    private static final float ALTO_LINEA = 9f;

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
                    "No se pudo generar el PDF de créditos", error);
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
            lienzo.texto("No hay créditos para este filtro.", MARGEN + 8,
                    lienzo.y - 18, lienzo.regular, 10, GRIS);
            lienzo.y -= 34;
        }

        int indice = 0;
        for (FiadoDto fiado : fiados) {
            float alto = altoFila(fiado, lienzo);

            if (lienzo.y - alto < 55) {
                lienzo.cerrarPagina();
                lienzo.nuevaPagina();
                dibujarEncabezado(lienzo, empresa, false);
                dibujarCabeceraTabla(lienzo);
            }

            dibujarFila(lienzo, fiado, indice % 2 == 0, alto);
            indice++;
        }

        lienzo.y -= 14;
        lienzo.texto("Generado el " + FORMATO_FECHA_HORA.format(
                        OffsetDateTime.now(zonaNegocio.zona())),
                MARGEN, lienzo.y, lienzo.regular, 8, GRIS);
    }

    private void dibujarEncabezado(Lienzo lienzo, Usuario empresa,
                                   boolean primera) throws IOException {

        float alto = primera ? 74f : 50f;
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

        if (primera) {
            lienzo.texto("Reporte de créditos", MARGEN + 14, lienzo.y - 60,
                    lienzo.negrita, 11, BLANCO);
        }

        lienzo.texto("Cuentas por cobrar",
                ANCHO - MARGEN - 160, lienzo.y - 24,
                lienzo.negrita, 12, BLANCO);

        lienzo.y -= alto + 12;
    }

    private void dibujarResumen(Lienzo lienzo, FiadoResumenDto resumen)
            throws IOException {

        float alto = 46f;
        float ancho = (CONTENIDO - 24) / 4;

        tarjeta(lienzo, MARGEN, alto, ancho,
                "PENDIENTES", resumen.pendientes() + " crédito(s)", ROJO);
        tarjeta(lienzo, MARGEN + ancho + 8, alto, ancho,
                "POR COBRAR", moneda(resumen.montoPendiente()), ROJO);
        tarjeta(lienzo, MARGEN + (ancho + 8) * 2, alto, ancho,
                "PAGADOS", resumen.pagados() + " crédito(s)", VERDE);
        tarjeta(lienzo, MARGEN + (ancho + 8) * 3, alto, ancho,
                "COBRADO", moneda(resumen.montoPagado()), VERDE);

        lienzo.y -= alto + 12;
    }

    private void tarjeta(Lienzo lienzo, float x, float alto, float ancho,
                         String etiqueta, String valor, Color color)
            throws IOException {
        lienzo.rect(x, lienzo.y - alto, ancho, alto, FONDO);
        lienzo.texto(etiqueta, x + 10, lienzo.y - 14,
                lienzo.negrita, 8, GRIS);
        lienzo.texto(valor, x + 10, lienzo.y - 32,
                lienzo.negrita, 10, color);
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

    private float altoFila(FiadoDto fiado, Lienzo lienzo) {
        int lineas = 1;

        for (int i = 0; i < COLUMNAS.length; i++) {
            String valor = valor(fiado, i);
            lineas = Math.max(lineas,
                    envolver(valor, lienzo.regular, TAMANO,
                            COLUMNAS[i] - 8).size());
        }

        return Math.max(20f, lineas * ALTO_LINEA + 7f);
    }

    private void dibujarFila(Lienzo lienzo, FiadoDto fiado, boolean alterna,
                             float alto) throws IOException {

        if (alterna) {
            lienzo.rect(MARGEN, lienzo.y - alto, CONTENIDO, alto, BLANCO);
        }

        float x = MARGEN;
        for (int i = 0; i < COLUMNAS.length; i++) {
            String texto = valor(fiado, i);
            PDFont fuente = (i == 7 || i == 8 || i == 9)
                    ? lienzo.negrita
                    : lienzo.regular;
            Color color = color(fiado, i);

            List<String> lineas = envolver(texto, fuente, TAMANO,
                    COLUMNAS[i] - 8);

            for (int linea = 0; linea < lineas.size(); linea++) {
                lienzo.texto(lineas.get(linea), x + 4,
                        lienzo.y - 10 - (linea * ALTO_LINEA),
                        fuente, TAMANO, color);
            }

            x += COLUMNAS[i];
        }

        lienzo.y -= alto;
        lienzo.linea(MARGEN, lienzo.y, MARGEN + CONTENIDO, lienzo.y, BORDE);
    }

    private Color color(FiadoDto fiado, int indice) {
        if (indice == 10) {
            return "PAGADO".equalsIgnoreCase(fiado.estado())
                    ? VERDE
                    : ROJO;
        }
        if (indice == 11) {
            return GRIS;
        }
        return TEXTO;
    }

    private String valor(FiadoDto fiado, int indice) {
        return switch (indice) {
            case 0 -> fecha(fiado.fecha());
            case 1 -> texto(fiado.deudorNombre());
            case 2 -> texto(fiado.deudorDocumento());
            case 3 -> texto(fiado.deudorTelefono());
            case 4 -> texto(fiado.local());
            case 5 -> texto(fiado.vendedor());
            case 6 -> fecha(fiado.fechaVencimiento());
            case 7 -> moneda(fiado.monto());
            case 8 -> moneda(fiado.montoPagado());
            case 9 -> moneda(fiado.saldo());
            case 10 -> estado(fiado);
            case 11 -> texto(fiado.nota());
            default -> "";
        };
    }

    private String estado(FiadoDto fiado) {
        if ("PAGADO".equalsIgnoreCase(fiado.estado())) {
            return "Pagado";
        }
        return fiado.montoPagado() != null
                && fiado.montoPagado().compareTo(BigDecimal.ZERO) > 0
                        ? "Abonando"
                        : "Pendiente";
    }

    private String fecha(OffsetDateTime valor) {
        return valor == null
                ? "—"
                : FORMATO_FECHA.format(valor.toLocalDate());
    }

    private String texto(String valor) {
        return valor != null && !valor.isBlank() ? valor : "—";
    }

    private String moneda(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(
                new Locale("es", "CO"));
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        BigDecimal monto = valor != null
                ? valor.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        return "$" + formato.format(monto);
    }

    private List<String> envolver(String texto, PDFont fuente,
                                  float tamano, float anchoMaximo) {
        List<String> partes = new ArrayList<>();

        if (texto == null || texto.isBlank()) {
            return List.of("—");
        }

        for (String parrafo : texto.split("\\R")) {
            String restante = parrafo.trim();

            while (!restante.isEmpty()) {
                if (ancho(fuente, tamano, restante) <= anchoMaximo) {
                    partes.add(restante);
                    break;
                }

                int corte = restante.length();

                while (corte > 1
                        && ancho(fuente, tamano, restante.substring(0, corte))
                                > anchoMaximo) {
                    corte--;
                }

                int espacio = restante.lastIndexOf(' ', corte);

                if (espacio > 0) {
                    corte = espacio;
                }

                partes.add(restante.substring(0, corte).trim());
                restante = restante.substring(corte).trim();
            }
        }

        return partes.isEmpty() ? List.of("—") : partes;
    }

    private float ancho(PDFont fuente, float tamano, String texto) {
        try {
            return fuente.getStringWidth(texto) / 1000f * tamano;
        } catch (IOException error) {
            return 0;
        }
    }

    /**
     * Maneja la página, el flujo de contenido y el encabezado del reporte.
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
            contenido.newLineAtOffset(MARGEN, 16);
            contenido.showText("InvenPlay · Reporte de créditos");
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
