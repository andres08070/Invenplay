package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalleDto;
import com.invenplay.demo.BD.VentaDto;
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
 * Recibo de venta en PDF tamaño tirilla (80 mm), listo para imprimir en una
 * impresora térmica o guardar desde el navegador.
 */
@Service
public class ReciboPdfServicio {

    /** 80 mm en puntos PDF (1 pt = 1/72 pulgada). */
    private static final float ANCHO = 80f * 72f / 25.4f;
    private static final float MARGEN = 8f;
    private static final float CONTENIDO = ANCHO - (MARGEN * 2);

    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Color TEXTO = new Color(0x2f2a2d);
    private static final Color GRIS = new Color(0x6c757d);
    private static final Color BORDE = new Color(0xb8aeb3);

    private static final int IZQUIERDA = 0;
    private static final int CENTRO = 1;

    private final ZonaHoraria zonaNegocio;

    public ReciboPdfServicio(ZonaHoraria zonaNegocio) {
        this.zonaNegocio = zonaNegocio;
    }

    public byte[] generar(Venta venta, Usuario empresa) {
        try (PDDocument documento = new PDDocument();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {

            PDFont normal = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA);
            PDFont negrita = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD);

            List<Linea> lineas = construir(venta, empresa, normal, negrita);

            float alto = MARGEN * 2;
            for (Linea linea : lineas) {
                alto += linea.alto();
            }

            PDPage pagina = new PDPage(
                    new PDRectangle(ANCHO, Math.max(alto, 100f)));
            documento.addPage(pagina);

            dibujar(documento, pagina, lineas);

            documento.save(salida);
            return salida.toByteArray();

        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo generar el recibo", error);
        }
    }

    private List<Linea> construir(Venta venta, Usuario empresa,
                                  PDFont normal, PDFont negrita) {

        VentaDto dto = new VentaDto(venta);
        List<Linea> lineas = new ArrayList<>();

        String nombreEmpresa = empresa != null
                && empresa.getNombreEmpresa() != null
                && !empresa.getNombreEmpresa().isBlank()
                        ? empresa.getNombreEmpresa()
                        : "InvenPlay";
        String nit = empresa != null && empresa.getNit() != null
                ? empresa.getNit()
                : "-";

        centrar(lineas, nombreEmpresa, negrita, 13, TEXTO, 0, 2);
        centrar(lineas, "NIT " + nit, normal, 8, GRIS, 0, 1);
        centrar(lineas, "RECIBO DE VENTA", negrita, 8, GRIS, 6, 1);
        centrar(lineas, "No. " + numero(dto.getIdVenta()), negrita, 9, TEXTO, 0, 4);

        separador(lineas);

        texto(lineas, "Fecha: " + fecha(dto.getFecha()), normal, 8.5f, TEXTO);
        texto(lineas, "Local: " + valor(dto.getLocal()), normal, 8.5f, TEXTO);
        texto(lineas, "Vendió: " + valor(dto.getVendedor()), normal, 8.5f, TEXTO);
        texto(lineas, "Pago: " + pago(dto.getMetodoPago()), normal, 8.5f, TEXTO);
        texto(lineas, "Estado: " + (dto.isDevuelta()
                ? "Devuelta"
                : estado(dto.getEstadoPago())), normal, 8.5f, TEXTO);

        if (dto.isDevuelta() && dto.getDevolucion() != null) {
            separador(lineas);
            centrar(lineas, "DEVOLUCIÓN", negrita, 8, TEXTO, 0, 3);
            texto(lineas, "Devuelve: " + valor(dto.getDevolucion().devueltoPor()),
                    normal, 8, TEXTO);
            if (dto.getDevolucion().documento() != null
                    && !dto.getDevolucion().documento().isBlank()) {
                texto(lineas, "Documento: " + dto.getDevolucion().documento(),
                        normal, 8, GRIS);
            }
            texto(lineas, "Motivo: " + valor(dto.getDevolucion().motivo()),
                    normal, 8, TEXTO);
            texto(lineas, "Reembolso: " + reembolso(
                    dto.getDevolucion().metodoReembolso())
                    + " " + moneda(dto.getDevolucion().monto()),
                    normal, 8, TEXTO);
            texto(lineas, "Fecha devolución: " + fecha(dto.getDevolucion().fecha()),
                    normal, 8, GRIS);
        }

        separador(lineas);

        List<VentaDetalleDto> detalles = dto.getDetalles() != null
                ? dto.getDetalles()
                : List.of();

        if (detalles.isEmpty()) {
            texto(lineas, "Sin productos registrados.", normal, 8, GRIS);
        }

        for (VentaDetalleDto detalle : detalles) {
            String cantidad = cantidad(detalle.getCantidad())
                    + " " + unidad(detalle.getUnidadMedida());
            texto(lineas, cantidad + " · " + valor(detalle.getNombre()),
                    normal, 8.5f, TEXTO, 1, 0);
            doble(lineas,
                    "   " + moneda(detalle.getPrecioUnitario()) + " c/u",
                    moneda(detalle.getSubtotal()),
                    normal, 8, GRIS, 0, 3);
        }

        separador(lineas);

        doble(lineas, "TOTAL", moneda(dto.getTotal()),
                negrita, 12, TEXTO, 3, 6);

        centrar(lineas, "Gracias por su compra.", normal, 8, TEXTO, 6, 1);
        centrar(lineas, "Documento no fiscal · InvenPlay", normal, 7, GRIS, 0, 0);

        return lineas;
    }

    private void dibujar(PDDocument documento, PDPage pagina,
                         List<Linea> lineas) throws IOException {

        try (PDPageContentStream contenido =
                     new PDPageContentStream(documento, pagina)) {

            float y = pagina.getMediaBox().getHeight() - MARGEN;

            for (Linea linea : lineas) {
                y -= linea.antes();

                if (linea.separador()) {
                    contenido.setStrokingColor(linea.color());
                    contenido.setLineWidth(0.5f);
                    contenido.moveTo(MARGEN, y - 0.5f);
                    contenido.lineTo(ANCHO - MARGEN, y - 0.5f);
                    contenido.stroke();
                    y -= linea.alto() - linea.antes();
                    continue;
                }

                float base = y - linea.tamano();

                if (linea.texto() != null && !linea.texto().isBlank()) {
                    float ancho = ancho(linea.fuente(), linea.tamano(),
                            linea.texto());
                    float x = switch (linea.alineacion()) {
                        case CENTRO -> (ANCHO - ancho) / 2;
                        default -> MARGEN;
                    };
                    escribir(contenido, linea.texto(), linea.fuente(),
                            linea.tamano(), linea.color(), x, base);
                }

                if (linea.derecha() != null && !linea.derecha().isBlank()) {
                    float ancho = ancho(linea.fuente(), linea.tamano(),
                            linea.derecha());
                    escribir(contenido, linea.derecha(), linea.fuente(),
                            linea.tamano(), linea.color(),
                            ANCHO - MARGEN - ancho, base);
                }

                y -= linea.tamano() * 1.3f + linea.despues();
            }
        }
    }

    private void escribir(PDPageContentStream contenido, String texto,
                          PDFont fuente, float tamano, Color color,
                          float x, float y) throws IOException {

        contenido.beginText();
        contenido.setFont(fuente, tamano);
        contenido.setNonStrokingColor(color);
        contenido.newLineAtOffset(x, y);
        contenido.showText(limpiar(texto));
        contenido.endText();
    }

    private void centrar(List<Linea> lineas, String texto, PDFont fuente,
                         float tamano, Color color,
                         float antes, float despues) {
        lineas.add(new Linea(texto, null, fuente, tamano, color,
                antes, despues, CENTRO, false));
    }

    private void texto(List<Linea> lineas, String texto, PDFont fuente,
                       float tamano, Color color) {
        texto(lineas, texto, fuente, tamano, color, 0, 0);
    }

    private void texto(List<Linea> lineas, String texto, PDFont fuente,
                       float tamano, Color color, float antes, float despues) {
        for (String parte : envolver(texto, fuente, tamano, CONTENIDO)) {
            lineas.add(new Linea(parte, null, fuente, tamano, color,
                    antes, despues, IZQUIERDA, false));
            antes = 0;
            despues = 0;
        }
    }

    private void doble(List<Linea> lineas, String izquierda, String derecha,
                       PDFont fuente, float tamano, Color color,
                       float antes, float despues) {
        lineas.add(new Linea(izquierda, derecha, fuente, tamano, color,
                antes, despues, IZQUIERDA, false));
    }

    private void separador(List<Linea> lineas) {
        lineas.add(new Linea(null, null, new PDType1Font(
                Standard14Fonts.FontName.HELVETICA), 1, BORDE,
                5, 4, IZQUIERDA, true));
    }

    private List<String> envolver(String texto, PDFont fuente,
                                  float tamano, float anchoMaximo) {
        List<String> partes = new ArrayList<>();

        if (texto == null || texto.isBlank()) {
            return partes;
        }

        for (String parrafo : limpiar(texto).split("\\R")) {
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

        return partes;
    }

    private float ancho(PDFont fuente, float tamano, String texto) {
        try {
            return fuente.getStringWidth(limpiar(texto)) / 1000f * tamano;
        } catch (IOException error) {
            return 0;
        }
    }

    private String fecha(OffsetDateTime valor) {
        if (valor == null) {
            return "-";
        }
        return FECHA_HORA.format(
                valor.atZoneSameInstant(zonaNegocio.zona()));
    }

    private String numero(Integer idVenta) {
        return idVenta == null
                ? "-"
                : String.format("%06d", idVenta);
    }

    private String pago(String metodo) {
        if (metodo == null) return "-";
        return switch (metodo.toUpperCase(Locale.ROOT)) {
            case "EFECTIVO" -> "Efectivo";
            case "DIGITAL" -> "Digital";
            case "FIADO" -> "Crédito";
            default -> metodo;
        };
    }

    private String reembolso(String metodo) {
        if (metodo == null) return "Sin reembolso";
        return switch (metodo.toUpperCase(Locale.ROOT)) {
            case "FISICO" -> "Efectivo";
            case "DIGITAL" -> "Transferencia";
            default -> "Sin reembolso";
        };
    }

    private String estado(String estado) {
        return "PENDIENTE".equalsIgnoreCase(estado)
                ? "Pendiente de pago"
                : "Pagada";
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

    private String cantidad(BigDecimal valor) {
        BigDecimal cantidad = valor != null ? valor : BigDecimal.ZERO;
        NumberFormat formato = NumberFormat.getNumberInstance(
                new Locale("es", "CO"));
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(2);
        return formato.format(cantidad);
    }

    private String unidad(String unidad) {
        if (unidad == null || unidad.isBlank()) {
            return "";
        }
        return switch (unidad.trim().toLowerCase(Locale.ROOT)) {
            case "unidad", "unidades" -> "und";
            case "libra", "libras" -> "lb";
            case "kilogramo", "kilogramos", "kg" -> "kg";
            case "gramo", "gramos", "g" -> "g";
            case "litro", "litros", "l" -> "L";
            case "mililitro", "mililitros", "ml" -> "ml";
            case "caja", "cajas" -> "caja";
            case "paquete", "paquetes" -> "paq";
            default -> unidad.trim();
        };
    }

    private String valor(String valor) {
        return valor != null && !valor.isBlank() ? valor : "-";
    }

    private String limpiar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replaceAll("[^\\u0000-\\u00FF]", "?");
    }

    private record Linea(String texto, String derecha, PDFont fuente,
                         float tamano, Color color, float antes,
                         float despues, int alineacion, boolean separador) {

        float alto() {
            return separador
                    ? antes + despues + 1f
                    : antes + (tamano * 1.3f) + despues;
        }
    }
}
