package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.Fiado;
import com.invenplay.demo.BD.FiadosDto;
import com.invenplay.demo.BD.PagoFiadoRequest;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.ExcelServicio;
import com.invenplay.demo.Servicio.FiadoServicio;
import com.invenplay.demo.Servicio.ReporteExcelServicio;
import com.invenplay.demo.Servicio.ReporteFiadosPdfServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Fiados (ventas a crédito): listado por local, cobro y reporte PDF.
 */
@RestController
@RequestMapping("/api/fiados")
public class Controlador_Fiados {

    @Autowired
    private FiadoServicio fiadoServicio;

    @Autowired
    private ReporteFiadosPdfServicio reportePdfServicio;

    @Autowired
    private ReporteExcelServicio reporteExcelServicio;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private SesionActual sesionActual;

    @Autowired
    private ZonaHoraria zonaNegocio;

    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> listar(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "estado", required = false) String estado,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Alcance alcance = alcance(empresa.getIdUsuario(), idEmpleado);

            FiadosDto datos = fiadoServicio.listar(
                    empresa.getIdUsuario(), alcance.idLocal(),
                    alcance.idVendedor(), estado);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("resumen", datos.resumen());
            respuesta.put("fiados", datos.fiados());
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @PostMapping("/{idFiado}/pagar")
    public ResponseEntity<?> pagar(
            @PathVariable Integer idFiado,
            @RequestBody PagoFiadoRequest body) {

        UsuarioSesion sesion = sesionActual.usuario();

        if (!(sesion.esEmpresa() || sesion.esEmpleado())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "message", "Solo el local o la empresa pueden cobrar un crédito"));
        }

        Integer idLocal = sesion.esEmpleado() ? sesion.idUsuario() : null;

        try {
            Fiado fiado = fiadoServicio.pagar(
                    idFiado, body != null ? body.getMedioPago() : null,
                    body != null ? body.getMonto() : null,
                    sesion.idEmpresa(), idLocal);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message",
                    "PAGADO".equalsIgnoreCase(fiado.getEstado())
                            ? "Crédito cobrado completamente"
                            : "Abono registrado. Todavía queda saldo");
            respuesta.put("idFiado", fiado.getIdFiado());
            respuesta.put("estado", fiado.getEstado());
            respuesta.put("medioPago", fiado.getMedioPago());
            respuesta.put("montoPagado", fiado.getMontoPagado());
            respuesta.put("saldo", fiado.getMonto()
                    .subtract(fiado.getMontoPagado()));
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @GetMapping("/{idUsuario}/pdf")
    public ResponseEntity<?> pdf(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "estado", required = false) String estado,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Alcance alcance = alcance(empresa.getIdUsuario(), idEmpleado);

            FiadosDto datos = fiadoServicio.listar(
                    empresa.getIdUsuario(), alcance.idLocal(),
                    alcance.idVendedor(), estado);

            byte[] pdf = reportePdfServicio.generar(datos, empresa);

            String filtro = estado == null || estado.isBlank()
                    ? "todos"
                    : estado.trim().toLowerCase();
            String archivo = "reporte-creditos-"
                    + zonaNegocio.hoy() + "-" + filtro + ".pdf";

            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(MediaType.APPLICATION_PDF);
            cabeceras.setContentDisposition(ContentDisposition.attachment()
                    .filename(archivo, StandardCharsets.UTF_8)
                    .build());
            cabeceras.setContentLength(pdf.length);
            cabeceras.setCacheControl("no-store");

            return new ResponseEntity<>(pdf, cabeceras, HttpStatus.OK);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @GetMapping("/{idUsuario}/excel")
    public ResponseEntity<?> excel(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "estado", required = false) String estado,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Alcance alcance = alcance(empresa.getIdUsuario(), idEmpleado);

            FiadosDto datos = fiadoServicio.listar(
                    empresa.getIdUsuario(), alcance.idLocal(),
                    alcance.idVendedor(), estado);

            byte[] excel = reporteExcelServicio.fiados(datos, empresa);

            String filtro = estado == null || estado.isBlank()
                    ? "todos"
                    : estado.trim().toLowerCase();
            String archivo = "reporte-creditos-"
                    + zonaNegocio.hoy() + "-" + filtro + ".xlsx";

            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(
                    MediaType.parseMediaType(ExcelServicio.CONTENT_TYPE));
            cabeceras.setContentDisposition(ContentDisposition.attachment()
                    .filename(archivo, StandardCharsets.UTF_8)
                    .build());
            cabeceras.setContentLength(excel.length);
            cabeceras.setCacheControl("no-store");

            return new ResponseEntity<>(excel, cabeceras, HttpStatus.OK);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    private record Alcance(Integer idLocal, Integer idVendedor) {
    }

    private Alcance alcance(Integer idEmpresa, Integer idEmpleado) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (sesion.esEmpresa()) {
            if (idEmpleado != null) {
                validarLocal(idEmpresa, idEmpleado);
            }
            return new Alcance(idEmpleado, null);
        }

        if (sesion.esEmpleado()) {
            return new Alcance(sesion.idUsuario(), null);
        }

        if (sesion.esVendedor()) {
            // El vendedor solo ve los créditos que él registró.
            return new Alcance(null, sesion.idUsuario());
        }

        throw new org.springframework.security.access.AccessDeniedException(
                "No puedes consultar los créditos");
    }

    private void validarLocal(Integer idEmpresa, Integer idEmpleado) {
        Usuario local = repositorioUsuario.findConRelaciones(idEmpleado)
                .orElseThrow(() -> new NoSuchElementException(
                        "El local no existe"));

        if (local.getEmpresa() == null
                || !local.getEmpresa().getIdUsuario().equals(idEmpresa)
                || local.getRol() == null
                || !"Empleado".equalsIgnoreCase(local.getRol().getNombre())) {
            throw new IllegalArgumentException(
                    "El local no pertenece a tu empresa");
        }
    }

    private Usuario empresaEfectiva(Integer idSolicitado) {
        Integer id = sesionActual.empresaPermitida(idSolicitado);

        Usuario cuenta = repositorioUsuario.findConRelaciones(id)
                .orElseThrow(() -> new NoSuchElementException(
                        "Usuario no encontrado"));

        return cuenta.getEmpresa() != null ? cuenta.getEmpresa() : cuenta;
    }
}
