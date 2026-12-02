package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.EstadoPagoDto;
import com.invenplay.demo.BD.OrdenPagoDto;
import com.invenplay.demo.BD.OrdenPagoRequest;
import com.invenplay.demo.Servicio.PagoServicio;
import com.invenplay.demo.Servicio.WompiServicio;
import com.invenplay.demo.config.SesionActual;

import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pagos de suscripción con Wompi.
 *
 * <p>Los endpoints de la empresa exigen sesión con rol {@code Empresa}; el
 * webhook de Wompi es público porque lo llama la pasarela, y se autentica con
 * la firma del evento, no con una sesión.</p>
 */
@RestController
@RequestMapping("/api/pagos")
public class Controlador_Pagos {

    private static final Logger registro = LoggerFactory.getLogger(Controlador_Pagos.class);

    @Autowired
    private PagoServicio pagoServicio;

    @Autowired
    private WompiServicio wompi;

    @Autowired
    private SesionActual sesionActual;

    /** Planes que la empresa puede comprar. */
    @GetMapping("/planes")
    public ResponseEntity<?> listarPlanes() {

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("habilitado", pagoServicio.pagosHabilitados());
        respuesta.put("planes", pagoServicio.planesDisponibles());
        return ResponseEntity.ok(respuesta);
    }

    /** Paquetes de locales adicionales. */
    @GetMapping("/planes-local")
    public ResponseEntity<?> listarPlanesLocal() {

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("habilitado", pagoServicio.pagosHabilitados());
        respuesta.put("planes", pagoServicio.planesLocalesDisponibles());
        return ResponseEntity.ok(respuesta);
    }

    /** Crea la orden y devuelve la URL firmada del checkout de Wompi. */
    @PostMapping("/orden")
    public ResponseEntity<?> crearOrden(@RequestBody OrdenPagoRequest solicitud) {

        OrdenPagoDto orden = pagoServicio.crearOrden(
                sesionActual.idEmpresa(),
                solicitud != null ? solicitud.idPlan() : null,
                solicitud != null ? solicitud.tipo() : null);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("orden", orden);
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Estado de una orden. El frontend lo consulta al volver de Wompi; si el
     * evento aún no llegó, intenta conciliar con el id de la transacción.
     */
    @GetMapping("/estado/{referencia}")
    public ResponseEntity<?> estado(
            @PathVariable String referencia,
            @RequestParam(name = "id", required = false) String idTransaccion) {

        EstadoPagoDto estado = pagoServicio.estado(
                sesionActual.idEmpresa(), referencia, idTransaccion);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("pago", estado);
        return ResponseEntity.ok(respuesta);
    }

    /** Últimos pagos de la empresa. */
    @GetMapping("/historial")
    public ResponseEntity<?> historial() {

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("pagos", pagoServicio.historial(sesionActual.idEmpresa()));
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Evento {@code transaction.updated} de Wompi. Responde 200 para que la
     * pasarela no reintente; 400 si la firma no es válida.
     */
    @PostMapping("/wompi/eventos")
    public ResponseEntity<?> evento(
            @RequestBody(required = false) JsonNode cuerpo,
            @RequestHeader(name = "X-Event-Checksum", required = false) String checksum) {

        if (cuerpo == null) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", "Evento vacío"));
        }

        if (!wompi.eventoValido(cuerpo, checksum)) {
            registro.warn("Evento de Wompi con firma inválida: se rechaza");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("success", false, "message", "Firma del evento inválida"));
        }

        pagoServicio.procesarEvento(cuerpo);

        return ResponseEntity.ok(Map.of("success", true, "received", true));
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

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<?> manejarNoDisponible(IllegalStateException error) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                Map.of("success", false, "message", error.getMessage()));
    }
}
