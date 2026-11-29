package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.CajaAperturaRequest;
import com.invenplay.demo.BD.CajaCierreRequest;
import com.invenplay.demo.BD.CajaDetalleDto;
import com.invenplay.demo.BD.CajaMovimientoRequest;
import com.invenplay.demo.BD.CajaSesionDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.CajaServicio;
import com.invenplay.demo.Servicio.ExcelServicio;
import com.invenplay.demo.Servicio.ReporteCierresPdfServicio;
import com.invenplay.demo.Servicio.ReporteExcelServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import com.invenplay.demo.config.ZonaHoraria;
import org.springframework.beans.factory.annotation.Autowired;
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

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Caja (dinero físico y digital) de cada local.
 *
 * <p>El empleado consulta y ajusta su propia caja. La empresa solo consulta
 * la de sus locales. El vendedor no tiene caja propia: sus ventas entran a
 * la caja del empleado del que depende.</p>
 */
@RestController
@RequestMapping("/api/caja")
public class Controlador_Caja {

    @Autowired
    private CajaServicio cajaServicio;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private SesionActual sesionActual;

    @Autowired
    private ZonaHoraria zonaNegocio;

    @Autowired
    private ReporteCierresPdfServicio reporteCierresPdfServicio;

    @Autowired
    private ReporteExcelServicio reporteExcelServicio;

    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> ver(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Integer idLocal = localConsultado(empresa.getIdUsuario(), idEmpleado);

            CajaDetalleDto caja = cajaServicio.obtenerDetalle(
                    empresa.getIdUsuario(), idLocal);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("caja", caja);
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @PostMapping("/movimiento")
    public ResponseEntity<?> movimiento(@RequestBody CajaMovimientoRequest solicitud) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (!sesion.esEmpleado()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "message", "Solo el empleado puede mover la caja de su local"));
        }

        try {
            cajaServicio.registrarManual(
                    sesion.idEmpresa(), sesion.idUsuario(), solicitud);

            CajaDetalleDto caja = cajaServicio.obtenerDetalle(
                    sesion.idEmpresa(), sesion.idUsuario());

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Movimiento de caja registrado");
            respuesta.put("caja", caja);
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @PostMapping("/abrir")
    public ResponseEntity<?> abrir(@RequestBody(required = false)
                                   CajaAperturaRequest solicitud) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (!sesion.esEmpleado()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "message", "Solo el empleado puede abrir su caja"));
        }

        try {
            CajaSesionDto apertura = cajaServicio.abrir(
                    sesion.idEmpresa(), sesion.idUsuario(), solicitud);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Caja abierta");
            respuesta.put("sesion", apertura);
            respuesta.put("caja", cajaServicio.obtenerDetalle(
                    sesion.idEmpresa(), sesion.idUsuario()));
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @PostMapping("/cerrar")
    public ResponseEntity<?> cerrar(@RequestBody(required = false)
                                    CajaCierreRequest solicitud) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (!sesion.esEmpleado()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "message", "Solo el empleado puede cerrar su caja"));
        }

        try {
            CajaSesionDto cierre = cajaServicio.cerrar(
                    sesion.idEmpresa(), sesion.idUsuario(), solicitud);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Caja cerrada");
            respuesta.put("sesion", cierre);
            respuesta.put("caja", cajaServicio.obtenerDetalle(
                    sesion.idEmpresa(), sesion.idUsuario()));
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @GetMapping("/{idUsuario}/cierres")
    public ResponseEntity<?> cierres(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado,
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Integer idLocal = localParaReporte(
                    empresa.getIdUsuario(), idEmpleado);
            LocalDate hasta = zonaNegocio.hoy();
            LocalDate desde = hasta.minusDays(dias(dias) - 1);

            List<CajaSesionDto> cierres = cajaServicio.listarCierres(
                    empresa.getIdUsuario(), idLocal, desde, hasta);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("desde", desde);
            respuesta.put("hasta", hasta);
            respuesta.put("cierres", cierres);
            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @GetMapping("/{idUsuario}/cierres/pdf")
    public ResponseEntity<?> cierresPdf(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado,
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Integer idLocal = localParaReporte(
                    empresa.getIdUsuario(), idEmpleado);
            LocalDate hasta = zonaNegocio.hoy();
            LocalDate desde = hasta.minusDays(dias(dias) - 1);

            List<CajaSesionDto> cierres = cajaServicio.listarCierres(
                    empresa.getIdUsuario(), idLocal, desde, hasta);

            byte[] pdf = reporteCierresPdfServicio.generar(
                    cierres, empresa, desde, hasta);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE,
                            MediaType.APPLICATION_PDF_VALUE)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"cierres-caja-"
                                    + desde + "-" + hasta + ".pdf\"")
                    .body(pdf);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    @GetMapping("/{idUsuario}/cierres/excel")
    public ResponseEntity<?> cierresExcel(
            @PathVariable Integer idUsuario,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado,
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        Usuario empresa = empresaEfectiva(idUsuario);

        try {
            Integer idLocal = localParaReporte(
                    empresa.getIdUsuario(), idEmpleado);
            LocalDate hasta = zonaNegocio.hoy();
            LocalDate desde = hasta.minusDays(dias(dias) - 1);

            List<CajaSesionDto> cierres = cajaServicio.listarCierres(
                    empresa.getIdUsuario(), idLocal, desde, hasta);

            byte[] excel = reporteExcelServicio.cierres(
                    cierres, empresa, desde, hasta);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE,
                            ExcelServicio.CONTENT_TYPE)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"cierres-caja-"
                                    + desde + "-" + hasta + ".xlsx\"")
                    .body(excel);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    private int dias(Integer dias) {
        if (dias == null) {
            return 30;
        }
        return Math.max(1, Math.min(dias, 365));
    }

    private Integer localParaReporte(Integer idEmpresa, Integer idEmpleado) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (sesion.esEmpleado()) {
            return sesion.idUsuario();
        }

        if (!sesion.esEmpresa()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "No puedes consultar los cierres de caja");
        }

        if (idEmpleado == null) {
            return null;
        }

        return validarLocalDeEmpresa(idEmpresa, idEmpleado);
    }

    private Integer localConsultado(Integer idEmpresa, Integer idEmpleado) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (sesion.esEmpleado()) {
            return sesion.idUsuario();
        }

        if (!sesion.esEmpresa()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "No puedes consultar la caja");
        }

        if (idEmpleado == null) {
            throw new IllegalArgumentException(
                    "Selecciona el local cuya caja quieres consultar");
        }

        return validarLocalDeEmpresa(idEmpresa, idEmpleado);
    }

    private Integer validarLocalDeEmpresa(Integer idEmpresa, Integer idEmpleado) {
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

        return idEmpleado;
    }

    private Usuario empresaEfectiva(Integer idSolicitado) {
        Integer id = sesionActual.empresaPermitida(idSolicitado);

        Usuario cuenta = repositorioUsuario.findConRelaciones(id)
                .orElseThrow(() -> new NoSuchElementException(
                        "Usuario no encontrado"));

        return cuenta.getEmpresa() != null ? cuenta.getEmpresa() : cuenta;
    }
}
