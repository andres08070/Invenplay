package com.invenplay.demo.Servicio;

import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generador mínimo de archivos .xlsx sin dependencias externas.
 *
 * <p>Cada hoja puede llevar un título, una descripción/metadatos y una tabla
 * con encabezado, columnas ajustadas, filtro y formato de moneda. El resumen
 * de cada reporte se envía en una hoja aparte para no mezclarlo con el
 * detalle.</p>
 */
@Service
public class ExcelServicio {

    public static final String CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";

    public record Hoja(String nombre, String titulo, List<String> metadatos,
                       List<String> cabeceras, List<List<Object>> filas,
                       int[] anchos, int[] columnasMoneda) {

        public Hoja(String nombre, List<String> cabeceras,
                    List<List<Object>> filas, int[] anchos) {
            this(nombre, null, List.of(), cabeceras, filas, anchos,
                    new int[0]);
        }
    }

    public byte[] generar(List<Hoja> hojas) {
        if (hojas == null || hojas.isEmpty()) {
            throw new IllegalArgumentException("El reporte no tiene datos");
        }

        try (ByteArrayOutputStream salida = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(salida)) {

            escribir(zip, "[Content_Types].xml", contentTypes(hojas));
            escribir(zip, "_rels/.rels", relacionesRaiz());
            escribir(zip, "xl/workbook.xml", workbook(hojas));
            escribir(zip, "xl/_rels/workbook.xml.rels", relacionesWorkbook(hojas));
            escribir(zip, "xl/styles.xml", estilos());

            for (int i = 0; i < hojas.size(); i++) {
                escribir(zip, "xl/worksheets/sheet" + (i + 1) + ".xml",
                        hoja(hojas.get(i)));
            }

            zip.finish();
            return salida.toByteArray();

        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo generar el archivo de Excel", error);
        }
    }

    private void escribir(ZipOutputStream zip, String nombre, String contenido)
            throws IOException {
        zip.putNextEntry(new ZipEntry(nombre));
        zip.write(contenido.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String contentTypes(List<Hoja> hojas) {
        StringBuilder xml = new StringBuilder(XML);
        xml.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
                .append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
                .append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
                .append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
                .append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");

        for (int i = 0; i < hojas.size(); i++) {
            xml.append("<Override PartName=\"/xl/worksheets/sheet")
                    .append(i + 1)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        }

        return xml.append("</Types>").toString();
    }

    private String relacionesRaiz() {
        return XML + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" "
                + "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" "
                + "Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private String workbook(List<Hoja> hojas) {
        StringBuilder xml = new StringBuilder(XML);
        xml.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
                .append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
                .append("<sheets>");

        for (int i = 0; i < hojas.size(); i++) {
            String nombre = nombreHoja(hojas.get(i).nombre(), i);
            xml.append("<sheet name=\"").append(xml(nombre)).append("\" sheetId=\"")
                    .append(i + 1).append("\" r:id=\"rId").append(i + 1)
                    .append("\"/>");
        }

        return xml.append("</sheets></workbook>").toString();
    }

    private String relacionesWorkbook(List<Hoja> hojas) {
        StringBuilder xml = new StringBuilder(XML);
        xml.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");

        for (int i = 0; i < hojas.size(); i++) {
            xml.append("<Relationship Id=\"rId").append(i + 1)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" ")
                    .append("Target=\"worksheets/sheet").append(i + 1)
                    .append(".xml\"/>");
        }

        xml.append("<Relationship Id=\"rId").append(hojas.size() + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" ")
                .append("Target=\"styles.xml\"/>");

        return xml.append("</Relationships>").toString();
    }

    private String estilos() {
        return XML + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<numFmts count=\"1\">"
                + "<numFmt numFmtId=\"164\" formatCode=\"&quot;$&quot;#,##0.00\"/>"
                + "</numFmts>"
                + "<fonts count=\"3\">"
                + "<font><sz val=\"10\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"10\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"16\"/><color rgb=\"FF4A1942\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"4\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF4A1942\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF7F2F4\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"2\">"
                + "<border><left/><right/><top/><bottom/><diagonal/></border>"
                + "<border><left/><right/><top/><bottom style=\"thin\"><color rgb=\"FFE6DDE2\"/></bottom><diagonal/></border>"
                + "</borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"6\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
                + "<xf numFmtId=\"4\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\" applyFill=\"1\"/>"
                + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyBorder=\"1\"/>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    private String hoja(Hoja hoja) {
        int totalColumnas = Math.max(1, hoja.cabeceras() != null
                ? hoja.cabeceras().size()
                : 1);
        String ultimaColumna = columna(totalColumnas);
        List<String> combinadas = new ArrayList<>();
        StringBuilder filas = new StringBuilder();
        int numeroFila = 1;

        String titulo = hoja.titulo();
        if (titulo != null && !titulo.isBlank()) {
            combinadas.add("A1:" + ultimaColumna + "1");
            filas.append(fila(numeroFila, List.of(titulo), false, null, 3));
            numeroFila++;
            numeroFila++;
        }

        List<String> metadatos = hoja.metadatos() != null
                ? hoja.metadatos()
                : List.of();
        for (String metadato : metadatos) {
            if (metadato == null || metadato.isBlank()) {
                continue;
            }
            combinadas.add("A" + numeroFila + ":" + ultimaColumna + numeroFila);
            filas.append(fila(numeroFila, List.of(metadato), false, null, 4));
            numeroFila++;
        }

        if (!metadatos.isEmpty()) {
            numeroFila++;
        }

        int filaEncabezado = numeroFila;
        filas.append(fila(filaEncabezado, hoja.cabeceras(), true,
                null, 1));
        numeroFila++;

        for (List<Object> datos : hoja.filas()) {
            filas.append(fila(numeroFila, datos, false,
                    hoja.columnasMoneda(), 0));
            numeroFila++;
        }

        StringBuilder xml = new StringBuilder(XML);
        xml.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
                .append("<sheetViews><sheetView workbookViewId=\"0\">")
                .append("<pane ySplit=\"").append(filaEncabezado)
                .append("\" topLeftCell=\"A").append(filaEncabezado + 1)
                .append("\" activePane=\"bottomLeft\" state=\"frozen\"/>")
                .append("</sheetView></sheetViews>");

        if (hoja.anchos() != null && hoja.anchos().length > 0) {
            xml.append("<cols>");
            for (int i = 0; i < hoja.anchos().length; i++) {
                xml.append("<col min=\"").append(i + 1)
                        .append("\" max=\"").append(i + 1)
                        .append("\" width=\"").append(hoja.anchos()[i])
                        .append("\" customWidth=\"1\"/>");
            }
            xml.append("</cols>");
        }

        xml.append("<sheetData>").append(filas).append("</sheetData>");

        if (numeroFila > filaEncabezado + 1) {
            xml.append("<autoFilter ref=\"A").append(filaEncabezado)
                    .append(":").append(ultimaColumna)
                    .append(numeroFila - 1).append("\"/>");
        }

        if (!combinadas.isEmpty()) {
            xml.append("<mergeCells count=\"").append(combinadas.size())
                    .append("\">");
            for (String rango : combinadas) {
                xml.append("<mergeCell ref=\"").append(rango).append("\"/>");
            }
            xml.append("</mergeCells>");
        }

        return xml.append("</worksheet>").toString();
    }

    private String fila(int numero, List<?> valores, boolean encabezado,
                        int[] columnasMoneda, int estiloFijo) {
        StringBuilder fila = new StringBuilder();
        fila.append("<row r=\"").append(numero).append("\">");

        if (valores != null) {
            for (int i = 0; i < valores.size(); i++) {
                Object valor = valores.get(i);
                String ref = columna(i + 1) + numero;

                if (valor == null || String.valueOf(valor).isBlank()) {
                    fila.append("<c r=\"").append(ref).append("\"/>");
                } else if (valor instanceof Number numeroValor) {
                    int estilo = estiloFijo;
                    if (!encabezado && estilo == 0) {
                        estilo = moneda(i + 1, columnasMoneda) ? 5 : 2;
                    }
                    fila.append("<c r=\"").append(ref)
                            .append("\" s=\"").append(estilo)
                            .append("\"><v>").append(numeroValor)
                            .append("</v></c>");
                } else if (valor instanceof Boolean booleano) {
                    fila.append("<c r=\"").append(ref)
                            .append("\" t=\"b\"><v>")
                            .append(booleano ? "1" : "0").append("</v></c>");
                } else {
                    int estilo = encabezado ? 1 : estiloFijo;
                    fila.append("<c r=\"").append(ref)
                            .append("\" t=\"inlineStr\"");
                    if (estilo > 0) {
                        fila.append(" s=\"").append(estilo).append("\"");
                    }
                    fila.append("><is><t xml:space=\"preserve\">")
                            .append(xml(String.valueOf(valor)))
                            .append("</t></is></c>");
                }
            }
        }

        return fila.append("</row>").toString();
    }

    private boolean moneda(int columna, int[] columnasMoneda) {
        if (columnasMoneda == null) {
            return false;
        }
        for (int numero : columnasMoneda) {
            if (numero == columna) {
                return true;
            }
        }
        return false;
    }

    private String columna(int numero) {
        StringBuilder letra = new StringBuilder();
        int valor = numero;

        while (valor > 0) {
            int resto = (valor - 1) % 26;
            letra.insert(0, (char) ('A' + resto));
            valor = (valor - 1) / 26;
        }

        return letra.toString();
    }

    private String nombreHoja(String nombre, int indice) {
        String limpio = nombre == null || nombre.isBlank()
                ? "Hoja" + (indice + 1)
                : nombre.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();

        if (limpio.isEmpty()) {
            limpio = "Hoja" + (indice + 1);
        }

        return limpio.length() > 31 ? limpio.substring(0, 31) : limpio;
    }

    private String xml(String valor) {
        return valor.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
