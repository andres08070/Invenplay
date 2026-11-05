package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.ResumenVentasDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDto;
import com.invenplay.demo.BD.VentaRequest;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.Servicio.VentaServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/ventas")
public class Controlador_Ventas {

    @Autowired
    private VentaServicio ventaServicio;

    @Autowired
    private InventarioServicio inventarioServicio;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private SesionActual sesionActual;

    /**
     * Historial de ventas de la empresa junto con sus totales.
     */
    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> listar(@PathVariable Integer idUsuario) {

        Integer idEmpresa = empresaEfectiva(idUsuario).getIdUsuario();

        // Un empleado ve solo lo que vendió su local; la empresa ve todo.
        Integer idLocal = localDeLaSesion();

        List<VentaDto> ventas = ventaServicio.listarVentas(idEmpresa, idLocal)
                .stream()
                .map(VentaDto::new)
                .toList();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("resumen", ventaServicio.obtenerResumen(idEmpresa, idLocal));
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
            // La empresa sale de la sesión; el id del cuerpo solo se usa
            // para comprobar que no se intenta operar sobre otra empresa.
            // El vendedor real es el usuario de la sesión (el local).
            Usuario empresa = empresaEfectiva(request.getIdUsuario());
            Integer idEmpresa = empresa.getIdUsuario();

            request.setIdUsuario(sesionActual.idUsuario());
            request.setIdUsuarioActual(sesionActual.idUsuario());

            Venta venta = ventaServicio.registrar(request);

            // La venta pertenece a la empresa; el vendedor es el local.
            Integer idLocal = venta.getEmpleado() != null
                    ? venta.getEmpleado().getIdUsuario()
                    : sesionActual.idUsuario();

            List<VentaDto> ventas = ventaServicio.listarVentas(idEmpresa, idLocal)
                    .stream()
                    .map(VentaDto::new)
                    .toList();

            ResumenVentasDto resumen = ventaServicio.obtenerResumen(idEmpresa, idLocal);

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Venta registrada correctamente");
            respuesta.put("venta", new VentaDto(venta));
            respuesta.put("ventas", ventas);
            respuesta.put("resumen", resumen);
            respuesta.put("productos",
                    inventarioServicio.listarPorLocal(idEmpresa, idLocal));
            respuesta.put("resumenInventario",
                    inventarioServicio.obtenerResumenLocal(idEmpresa, idLocal));

            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("success", false, "message", e.getMessage())
            );
        }
    }

    private Usuario empresaEfectiva(Integer idSolicitado) {
        Integer id = sesionActual.empresaPermitida(idSolicitado);

        Usuario cuenta = repositorioUsuario.findConRelaciones(id)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado"));

        return cuenta.getEmpresa() != null ? cuenta.getEmpresa() : cuenta;
    }

    /** Un empleado solo ve sus ventas; la empresa ve las de toda la empresa. */
    private Integer localDeLaSesion() {
        UsuarioSesion sesion = sesionActual.usuario();

        return sesion != null && "Empleado".equalsIgnoreCase(sesion.rol())
                ? sesion.idUsuario()
                : null;
    }
}
