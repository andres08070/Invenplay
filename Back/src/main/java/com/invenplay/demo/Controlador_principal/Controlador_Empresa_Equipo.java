package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.CrearCuentaEquipoRequest;
import com.invenplay.demo.BD.CuentaEquipoDto;
import com.invenplay.demo.BD.EstadoEquipoDto;
import com.invenplay.demo.Servicio.EmpresaEquipoServicio;
import com.invenplay.demo.config.SesionActual;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Primeros pasos de una empresa: crear su primer local y el primer vendedor
 * de ese local.
 *
 * <p>Solo el rol {@code Empresa} (ver {@code SecurityConfig}) y solo con la
 * membresía vigente. El resto de locales y vendedores los sigue creando el
 * administrador.</p>
 */
@RestController
@RequestMapping("/api/empresa/equipo")
public class Controlador_Empresa_Equipo {

    @Autowired
    private EmpresaEquipoServicio equipoServicio;

    @Autowired
    private SesionActual sesionActual;

    /** Estado del equipo inicial, para que el panel sepa qué ofrecer. */
    @GetMapping
    public ResponseEntity<?> estado() {

        EstadoEquipoDto estado = equipoServicio.estado(sesionActual.idEmpresa());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("equipo", estado);
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/local")
    public ResponseEntity<?> crearLocal(
            @RequestBody CrearCuentaEquipoRequest solicitud) {

        CuentaEquipoDto local = equipoServicio.crearLocal(
                sesionActual.idEmpresa(), solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Local creado. Ahora crea su primer vendedor.");
        respuesta.put("cuenta", local);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    @GetMapping("/locales/{idLocal}/vendedores")
    public ResponseEntity<?> listarVendedores(@PathVariable Integer idLocal) {

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("vendedores",
                equipoServicio.vendedores(sesionActual.idEmpresa(), idLocal));
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/locales/{idLocal}/vendedor")
    public ResponseEntity<?> crearVendedor(
            @PathVariable Integer idLocal,
            @RequestBody CrearCuentaEquipoRequest solicitud) {

        CuentaEquipoDto vendedor = equipoServicio.crearVendedor(
                sesionActual.idEmpresa(), idLocal, solicitud);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Vendedor creado. Ya puede iniciar sesión.");
        respuesta.put("cuenta", vendedor);
        return ResponseEntity.status(HttpStatus.CREATED).body(respuesta);
    }

    /**
     * Quita un vendedor del local. Inactiva la cuenta (no borra), así que sus
     * ventas y fiados se conservan.
     */
    @DeleteMapping("/locales/{idLocal}/vendedores/{idVendedor}")
    public ResponseEntity<?> quitarVendedor(
            @PathVariable Integer idLocal,
            @PathVariable Integer idVendedor) {

        equipoServicio.inactivarVendedor(
                sesionActual.idEmpresa(), idLocal, idVendedor);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Vendedor desactivado. Ya no tiene acceso al local."));
    }

    /* ---------------------------------------------------------
       Errores
       --------------------------------------------------------- */

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> manejarValidacion(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", error.getMessage()));
    }

    /** Membresía vencida o cuenta inactiva: no puede crear equipo. */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<?> manejarEstado(IllegalStateException error) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "success", false,
                "codigo", "MEMBRESIA_INACTIVA",
                "message", error.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> manejarDuplicado(DataIntegrityViolationException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "success", false,
                "message", "Ya existe una cuenta con ese correo"));
    }
}
