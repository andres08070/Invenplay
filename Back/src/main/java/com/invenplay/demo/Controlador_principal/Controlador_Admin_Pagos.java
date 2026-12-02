package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.ConfiguracionPagosDto;
import com.invenplay.demo.BD.ConfiguracionPagosRequest;
import com.invenplay.demo.BD.PagosAdminDto;
import com.invenplay.demo.BD.PlanDto;
import com.invenplay.demo.BD.PlanLocalDto;
import com.invenplay.demo.BD.PlanLocalRequest;
import com.invenplay.demo.BD.PlanRequest;
import com.invenplay.demo.Servicio.ConfiguracionPagosServicio;
import com.invenplay.demo.Servicio.PagoServicio;
import com.invenplay.demo.config.SesionActual;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administración de membresías y pagos: planes, pagos recibidos y
 * configuración de la pasarela. Solo responde al rol {@code Administrador}
 * (ver {@code SecurityConfig}: {@code /api/admin/**}).
 */
@RestController
@RequestMapping("/api/admin")
public class Controlador_Admin_Pagos {

    private static final Logger registro =
            LoggerFactory.getLogger(Controlador_Admin_Pagos.class);

    @Autowired
    private PagoServicio pagoServicio;

    @Autowired
    private ConfiguracionPagosServicio configuracionServicio;

    @Autowired
    private com.invenplay.demo.Servicio.EmpresaEquipoServicio equipoServicio;

    @Autowired
    private SesionActual sesionActual;

    /* ---------------------------------------------------------
       Planes
       --------------------------------------------------------- */

    @GetMapping("/planes")
    public ResponseEntity<?> listarPlanes() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("planes", pagoServicio.listarPlanes());
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/planes")
    public ResponseEntity<?> crearPlan(@RequestBody PlanRequest solicitud) {

        PlanDto plan = pagoServicio.crearPlan(solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Plan creado correctamente");
        respuesta.put("plan", plan);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @PutMapping("/planes/{idPlan}")
    public ResponseEntity<?> actualizarPlan(
            @PathVariable Integer idPlan,
            @RequestBody PlanRequest solicitud) {

        PlanDto plan = pagoServicio.actualizarPlan(idPlan, solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Plan actualizado correctamente");
        respuesta.put("plan", plan);
        return ResponseEntity.ok(respuesta);
    }

    @DeleteMapping("/planes/{idPlan}")
    public ResponseEntity<?> eliminarPlan(@PathVariable Integer idPlan) {
        pagoServicio.eliminarPlan(idPlan);
        return ResponseEntity.ok(
                Map.of("success", true, "message", "Plan eliminado correctamente")
        );
    }

    /* ---------------------------------------------------------
       Paquetes de locales adicionales
       --------------------------------------------------------- */

    @GetMapping("/planes-local")
    public ResponseEntity<?> listarPlanesLocal() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("planes", pagoServicio.listarPlanesLocal());
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/planes-local")
    public ResponseEntity<?> crearPlanLocal(@RequestBody PlanLocalRequest solicitud) {

        PlanLocalDto plan = pagoServicio.crearPlanLocal(solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Paquete de locales creado");
        respuesta.put("plan", plan);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @PutMapping("/planes-local/{idPlanLocal}")
    public ResponseEntity<?> actualizarPlanLocal(
            @PathVariable Integer idPlanLocal,
            @RequestBody PlanLocalRequest solicitud) {

        PlanLocalDto plan = pagoServicio.actualizarPlanLocal(idPlanLocal, solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Paquete de locales actualizado");
        respuesta.put("plan", plan);
        return ResponseEntity.ok(respuesta);
    }

    @DeleteMapping("/planes-local/{idPlanLocal}")
    public ResponseEntity<?> eliminarPlanLocal(
            @PathVariable Integer idPlanLocal) {

        pagoServicio.eliminarPlanLocal(idPlanLocal);

        return ResponseEntity.ok(
                Map.of("success", true, "message", "Paquete eliminado"));
    }

    /* ---------------------------------------------------------
       Pagos
       --------------------------------------------------------- */

    /**
     * Pagos con filtros. {@code estado} vacío = todos; {@code dias} nulo o 0
     * = todo el histórico; {@code texto} busca por empresa, correo, NIT o
     * referencia.
     */
    @GetMapping("/pagos")
    public ResponseEntity<?> listarPagos(
            @RequestParam(name = "estado", required = false) String estado,
            @RequestParam(name = "texto", required = false) String texto,
            @RequestParam(name = "dias", required = false) Integer dias) {

        PagosAdminDto datos = pagoServicio.buscarPagos(estado, texto, dias);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("resumen", datos.resumen());
        respuesta.put("pagos", datos.pagos());
        return ResponseEntity.ok(respuesta);
    }

    /* ---------------------------------------------------------
       Locales
       --------------------------------------------------------- */

    /**
     * Fuerza la revisión de licencias: inactiva los locales sin cupo y
     * reactiva los que ya caben. Normalmente lo hace una tarea cada 30 s.
     */
    @PostMapping("/locales/sincronizar")
    public ResponseEntity<?> sincronizarLocales() {
        equipoServicio.sincronizarTodas();

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Licencias revisadas"));
    }

    /* ---------------------------------------------------------
       Configuración de la pasarela
       --------------------------------------------------------- */

    @GetMapping("/pagos/configuracion")
    public ResponseEntity<?> obtenerConfiguracion() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("configuracion", configuracionServicio.obtener());
        return ResponseEntity.ok(respuesta);
    }

    @PutMapping("/pagos/configuracion")
    public ResponseEntity<?> guardarConfiguracion(
            @RequestBody ConfiguracionPagosRequest solicitud) {

        ConfiguracionPagosDto configuracion = configuracionServicio.guardar(
                solicitud, sesionActual.idUsuario());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", configuracion.habilitado()
                ? "Llaves guardadas. El cobro en línea quedó habilitado."
                : "Llaves guardadas, pero todavía falta alguna para habilitar el cobro.");
        respuesta.put("configuracion", configuracion);
        return ResponseEntity.ok(respuesta);
    }

    /** Borra lo guardado y vuelve a las variables de entorno. */
    @DeleteMapping("/pagos/configuracion")
    public ResponseEntity<?> restablecerConfiguracion() {

        ConfiguracionPagosDto configuracion = configuracionServicio.restablecer();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Se quitó la configuración del panel. "
                + "Ahora se usan las variables de entorno.");
        respuesta.put("configuracion", configuracion);
        return ResponseEntity.ok(respuesta);
    }

    /* ---------------------------------------------------------
       Errores
       --------------------------------------------------------- */

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> manejarValidacion(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", error.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<?> manejarNoEncontrado(NoSuchElementException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("success", false, "message", error.getMessage()));
    }

    /**
     * Choque contra una restricción de la base (por ejemplo, dos planes con
     * los mismos días, o una tabla sin la migración aplicada). Se registra el
     * detalle en el log y se responde algo entendible en lugar de un 500 mudo.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> manejarIntegridad(DataIntegrityViolationException error) {

        registro.error("Error de integridad en administración de pagos", error);

        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "success", false,
                "message", "No se pudo guardar: ya existe un registro con esos datos "
                        + "o falta aplicar una migración de la base."));
    }
}
