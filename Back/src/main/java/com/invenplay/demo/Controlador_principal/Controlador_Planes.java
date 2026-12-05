package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.Servicio.PagoServicio;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Planes de suscripción públicos.
 *
 * <p>La página de inicio (accesible sin sesión) los muestra antes de crear
 * la cuenta. Solo se exponen los planes activos y su información comercial:
 * días, precio, etiqueta y si están en promoción. No hay datos de empresas,
 * pagos ni configuración de Wompi.</p>
 */
@RestController
@RequestMapping("/api/planes")
public class Controlador_Planes {

    private final PagoServicio pagoServicio;

    public Controlador_Planes(PagoServicio pagoServicio) {
        this.pagoServicio = pagoServicio;
    }

    /** Planes activos que puede comprar una empresa. */
    @GetMapping
    public ResponseEntity<?> listar() {

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("planes", pagoServicio.planesDisponibles());
        return ResponseEntity.ok(respuesta);
    }
}
