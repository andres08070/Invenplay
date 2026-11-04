package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.LocalInventarioDto;
import com.invenplay.demo.BD.VentasEmpresaDto;
import com.invenplay.demo.BD.VentasPorLocalDto;
import com.invenplay.demo.Servicio.EmpresaServicio;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.config.SesionActual;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints del panel de la cuenta de empresa. La empresa se toma siempre
 * de la sesión: no se aceptan ids de empresa por parámetro.
 */
@RestController
@RequestMapping("/api/empresa")
public class Controlador_Empresa {

    @Autowired
    private EmpresaServicio empresaServicio;

    @Autowired
    private InventarioServicio inventarioServicio;

    @Autowired
    private SesionActual sesionActual;

    /**
     * Empleados que pertenecen a la empresa de la sesión.
     */
    @GetMapping("/empleados")
    public ResponseEntity<?> listarEmpleados() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("empleados",
                empresaServicio.listarEmpleados(sesionActual.idEmpresa()));
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Locales (empleados) con su inventario y sus ventas de los últimos 30
     * días.
     */
    @GetMapping("/locales")
    public ResponseEntity<?> listarLocales() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("locales",
                empresaServicio.listarLocales(sesionActual.idEmpresa()));
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Inventario de un local concreto. Solo se puede consultar un empleado
     * de la propia empresa.
     */
    @GetMapping("/locales/{idEmpleado}/inventario")
    public ResponseEntity<?> inventarioLocal(@PathVariable Integer idEmpleado) {
        try {
            LocalInventarioDto datos = empresaServicio.inventarioLocal(
                    sesionActual.idEmpresa(), idEmpleado);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("local", datos.local());
            respuesta.put("productos", datos.productos());
            respuesta.put("resumen", datos.resumen());
            respuesta.put("umbralStockBajo",
                    inventarioServicio.getStockBajoMinimo());

            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", error.getMessage()));
        }
    }

    /**
     * Ventas del periodo agrupadas por local, para la gráfica del panel.
     */
    @GetMapping("/ventas-por-local")
    public ResponseEntity<?> ventasPorLocal(
            @RequestParam(name = "dias", defaultValue = "30") Integer dias) {

        VentasPorLocalDto datos =
                empresaServicio.ventasPorLocal(sesionActual.idEmpresa(), dias);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("dias", datos.dias());
        respuesta.put("total", datos.total());
        respuesta.put("ganancia", datos.ganancia());
        respuesta.put("locales", datos.locales());
        return ResponseEntity.ok(respuesta);
    }

    /**
     * Ventas de todos los locales (o de uno concreto) en un periodo.
     */
    @GetMapping("/ventas")
    public ResponseEntity<?> ventas(
            @RequestParam(name = "dias", defaultValue = "30") Integer dias,
            @RequestParam(name = "idEmpleado", required = false) Integer idEmpleado) {

        try {
            VentasEmpresaDto datos = empresaServicio.ventas(
                    sesionActual.idEmpresa(), dias, idEmpleado);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("dias", datos.dias());
            respuesta.put("total", datos.total());
            respuesta.put("ganancia", datos.ganancia());
            respuesta.put("cantidad", datos.cantidad());
            respuesta.put("ticketPromedio", datos.ticketPromedio());
            respuesta.put("ventas", datos.ventas());

            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", error.getMessage()));
        }
    }
}
