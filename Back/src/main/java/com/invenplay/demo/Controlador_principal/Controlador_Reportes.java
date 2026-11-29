package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.ExcelServicio;
import com.invenplay.demo.Servicio.ReporteDiarioPdfServicio;
import com.invenplay.demo.Servicio.ReporteExcelServicio;
import com.invenplay.demo.Servicio.ReportePdfServicio;
import com.invenplay.demo.Servicio.ReporteServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/reportes")
public class Controlador_Reportes {

    @Autowired
    private ReporteServicio reporteServicio;

    @Autowired
    private ReportePdfServicio reportePdfServicio;

    @Autowired
    private ReporteExcelServicio reporteExcelServicio;

    @Autowired
    private ReporteDiarioPdfServicio reporteDiarioPdfServicio;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private SesionActual sesionActual;

    /** Zona del negocio: el nombre del PDF usa la fecha de Colombia. */
    @Autowired
    private ZonaHoraria zonaNegocio;

    /**
     * Reporte de ventas de la empresa para los últimos días indicados.
     * Ejemplo: /api/reportes/ventas/1?dias=30
     */
    @GetMapping("/ventas/{idUsuario}")
    public ResponseEntity<?> reporteVentas(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("reporte", reporteServicio.generar(
                    empresa.getIdUsuario(), idLocalDeLaSesion(),
                    idVendedorDeLaSesion(), dias));
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    /**
     * Descarga el reporte de ventas como PDF.
     * Ejemplo: /api/reportes/ventas/1/pdf?dias=30
     */
    @GetMapping("/ventas/{idUsuario}/pdf")
    public ResponseEntity<?> reporteVentasPdf(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            var reporte = reporteServicio.generar(
                    empresa.getIdUsuario(), idLocalDeLaSesion(),
                    idVendedorDeLaSesion(), dias);
            byte[] pdf = reportePdfServicio.generar(reporte, empresa);

            int diasPdf = reporte.getResumen() != null ? reporte.getResumen().getDias() : dias;
            String archivo = "reporte-ventas-"
                    + zonaNegocio.hoy() + "-" + diasPdf + "dias.pdf";

            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(MediaType.APPLICATION_PDF);
            cabeceras.setContentDisposition(ContentDisposition.attachment()
                    .filename(archivo, StandardCharsets.UTF_8)
                    .build());
            cabeceras.setContentLength(pdf.length);
            cabeceras.setCacheControl("no-store");

            return new ResponseEntity<>(pdf, cabeceras, HttpStatus.OK);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    @GetMapping("/ventas/{idUsuario}/excel")
    public ResponseEntity<?> reporteVentasExcel(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            var reporte = reporteServicio.generar(
                    empresa.getIdUsuario(), idLocalDeLaSesion(),
                    idVendedorDeLaSesion(), dias);
            byte[] excel = reporteExcelServicio.ventas(reporte, empresa);

            int diasExcel = reporte.getResumen() != null
                    ? reporte.getResumen().getDias()
                    : dias;
            String archivo = "reporte-ventas-"
                    + zonaNegocio.hoy() + "-" + diasExcel + "dias.xlsx";

            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(
                    MediaType.parseMediaType(ExcelServicio.CONTENT_TYPE));
            cabeceras.setContentDisposition(ContentDisposition.attachment()
                    .filename(archivo, StandardCharsets.UTF_8)
                    .build());
            cabeceras.setContentLength(excel.length);
            cabeceras.setCacheControl("no-store");

            return new ResponseEntity<>(excel, cabeceras, HttpStatus.OK);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    @GetMapping("/ventas/{idUsuario}/diario/pdf")
    public ResponseEntity<?> reporteDiarioPdf(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "fecha", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            LocalDate dia = fecha != null ? fecha : zonaNegocio.hoy();
            var reporte = reporteServicio.generarDia(
                    empresa.getIdUsuario(), idLocalDeLaSesion(),
                    idVendedorDeLaSesion(), dia);
            byte[] pdf = reporteDiarioPdfServicio.generar(
                    reporte, empresa, dia);

            String archivo = "reporte-diario-" + dia + ".pdf";

            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(MediaType.APPLICATION_PDF);
            cabeceras.setContentDisposition(ContentDisposition.attachment()
                    .filename(archivo, StandardCharsets.UTF_8)
                    .build());
            cabeceras.setContentLength(pdf.length);
            cabeceras.setCacheControl("no-store");

            return new ResponseEntity<>(pdf, cabeceras, HttpStatus.OK);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/ventas/{idUsuario}/diario/excel")
    public ResponseEntity<?> reporteDiarioExcel(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "fecha", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            LocalDate dia = fecha != null ? fecha : zonaNegocio.hoy();
            var reporte = reporteServicio.generarDia(
                    empresa.getIdUsuario(), idLocalDeLaSesion(),
                    idVendedorDeLaSesion(), dia);
            byte[] excel = reporteExcelServicio.diario(
                    reporte, empresa, dia);

            String archivo = "reporte-diario-" + dia + ".xlsx";

            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(
                    MediaType.parseMediaType(ExcelServicio.CONTENT_TYPE));
            cabeceras.setContentDisposition(ContentDisposition.attachment()
                    .filename(archivo, StandardCharsets.UTF_8)
                    .build());
            cabeceras.setContentLength(excel.length);
            cabeceras.setCacheControl("no-store");

            return new ResponseEntity<>(excel, cabeceras, HttpStatus.OK);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage()));
        }
    }

    private Usuario empresaEfectiva(Integer idSolicitado) {
        Integer id = sesionActual.empresaPermitida(idSolicitado);

        Usuario cuenta = repositorioUsuario.findConRelaciones(id)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado"));

        return cuenta.getEmpresa() != null ? cuenta.getEmpresa() : cuenta;
    }

    /**
     * El empleado ve el reporte de su local, incluidas las ventas de sus
     * vendedores. El vendedor ve solo sus propias ventas. {@code null} en
     * ambos = todas las ventas de la empresa.
     */
    private Integer idLocalDeLaSesion() {
        UsuarioSesion sesion = sesionActual.usuario();

        return sesion != null && sesion.esEmpleado()
                ? sesion.idUsuario()
                : null;
    }

    private Integer idVendedorDeLaSesion() {
        UsuarioSesion sesion = sesionActual.usuario();

        return sesion != null && sesion.esVendedor()
                ? sesion.idUsuario()
                : null;
    }
}
