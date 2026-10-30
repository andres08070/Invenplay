package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.ResumenVentasDto;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDto;
import com.invenplay.demo.BD.VentaRequest;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.Servicio.VentaServicio;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ventas")
public class Controlador_Ventas {

    @Autowired
    private VentaServicio ventaServicio;

    @Autowired
    private InventarioServicio inventarioServicio;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    /**
     * Historial de ventas de la empresa junto con sus totales.
     */
    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> listar(@PathVariable Integer idUsuario) {

        if (repositorioUsuario.findByIdUsuario(idUsuario).isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("success", false, "message", "Usuario no encontrado")
            );
        }

        List<VentaDto> ventas = ventaServicio.listarVentas(idUsuario)
                .stream()
                .map(VentaDto::new)
                .toList();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("resumen", ventaServicio.obtenerResumen(idUsuario));
        respuesta.put("ventas", ventas);

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Registra una venta, descuenta el stock y devuelve el inventario y el
     * historial actualizados.
     */
    @PostMapping
    public ResponseEntity<?> registrar(@RequestBody VentaRequest request) {

        try {
            Venta venta = ventaServicio.registrar(request);

            Integer idUsuario = request.getIdUsuario();
            List<VentaDto> ventas = ventaServicio.listarVentas(idUsuario)
                    .stream()
                    .map(VentaDto::new)
                    .toList();

            ResumenVentasDto resumen = ventaServicio.obtenerResumen(idUsuario);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Venta registrada correctamente");
            respuesta.put("venta", new VentaDto(venta));
            respuesta.put("ventas", ventas);
            respuesta.put("resumen", resumen);
            respuesta.put("productos", inventarioServicio.listarPorUsuario(idUsuario));
            respuesta.put("resumenInventario", inventarioServicio.obtenerResumen(idUsuario));

            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }
}
