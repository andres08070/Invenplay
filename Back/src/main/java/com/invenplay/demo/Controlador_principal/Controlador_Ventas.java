package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.DevolucionDto;
import com.invenplay.demo.BD.DevolucionRequest;
import com.invenplay.demo.BD.DevolucionVenta;
import com.invenplay.demo.BD.ResumenVentasDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDto;
import com.invenplay.demo.BD.VentaRequest;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.DevolucionServicio;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.Servicio.ReciboPdfServicio;
import com.invenplay.demo.Servicio.VentaServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

    @Autowired
    private ReciboPdfServicio reciboPdfServicio;

    @Autowired
    private DevolucionServicio devolucionServicio;

    /**
     * Historial de ventas de la empresa junto con sus totales.
     *
     * <p>La empresa ve todo; el empleado ve las ventas de su local y las de
     * sus vendedores; el vendedor ve solo las suyas.</p>
     */
    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> listar(@PathVariable Integer idUsuario) {

        Integer idEmpresa = empresaEfectiva(idUsuario).getIdUsuario();

        Integer idLocal = idLocalDeLaSesion();
        Integer idVendedor = idVendedorDeLaSesion();

        List<VentaDto> ventas = ventaServicio
                .listarVentas(idEmpresa, idLocal, idVendedor)
                .stream()
                .map(VentaDto::new)
                .toList();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("resumen",
                ventaServicio.obtenerResumen(idEmpresa, idLocal, idVendedor));
        respuesta.put("ventas", ventas);

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Recibo de una venta en PDF tamaño tirilla (80 mm). Respeta el mismo
     * alcance que el historial: empresa, local o vendedor.
     */
    @GetMapping("/{idVenta}/recibo.pdf")
    public ResponseEntity<?> recibo(@PathVariable Integer idVenta) {
        UsuarioSesion sesion = sesionActual.usuario();

        if (!(sesion.esEmpresa() || sesion.esEmpleado() || sesion.esVendedor())) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "No puedes generar recibos"));
        }

        try {
            Usuario empresa = empresaEfectiva(sesion.idEmpresa());
            Venta venta = ventaServicio.obtenerParaRecibo(
                    idVenta, empresa.getIdUsuario(),
                    idLocalDeLaSesion(), idVendedorDeLaSesion());

            byte[] pdf = reciboPdfServicio.generar(venta, empresa);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE,
                            MediaType.APPLICATION_PDF_VALUE)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"recibo-"
                                    + idVenta + ".pdf\"")
                    .body(pdf);

        } catch (IllegalArgumentException | NoSuchElementException error) {
            return ResponseEntity.status(404).body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
    }

    /**
     * Registra la devolución total de un recibo. Repone el stock, mueve la
     * caja y deja el motivo y la persona que devuelve.
     */
    @PostMapping("/{idVenta}/devolucion")
    public ResponseEntity<?> devolver(
            @PathVariable Integer idVenta,
            @RequestBody DevolucionRequest solicitud) {

        UsuarioSesion sesion = sesionActual.usuario();

        if (!(sesion.esEmpresa() || sesion.esEmpleado() || sesion.esVendedor())) {
            return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "No puedes registrar devoluciones"));
        }

        try {
            Usuario empresa = empresaEfectiva(sesion.idEmpresa());
            Integer idEmpresa = empresa.getIdUsuario();

            Venta venta = ventaServicio.obtenerParaRecibo(
                    idVenta, idEmpresa,
                    idLocalDeLaSesion(), idVendedorDeLaSesion());

            DevolucionVenta devolucion = devolucionServicio.registrar(
                    venta, solicitud, sesion);

            List<VentaDto> ventas = ventaServicio
                    .listarVentas(idEmpresa, idLocalDeLaSesion(), idVendedorDeLaSesion())
                    .stream()
                    .map(VentaDto::new)
                    .toList();

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Devolución registrada correctamente");
            respuesta.put("devolucion", new DevolucionDto(devolucion));
            respuesta.put("venta", new VentaDto(venta));
            respuesta.put("ventas", ventas);
            respuesta.put("resumen", ventaServicio.obtenerResumen(
                    idEmpresa, idLocalDeLaSesion(), idVendedorDeLaSesion()));

            if (venta.getEmpleado() != null) {
                Integer idLocalVenta = venta.getEmpleado().getIdUsuario();
                respuesta.put("productos",
                        inventarioServicio.listarPorLocal(idEmpresa, idLocalVenta));
                respuesta.put("resumenInventario",
                        inventarioServicio.obtenerResumenLocal(idEmpresa, idLocalVenta));
            }

            return ResponseEntity.ok(respuesta);

        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        } catch (NoSuchElementException error) {
            return ResponseEntity.status(404).body(Map.of(
                    "success", false,
                    "message", error.getMessage()));
        }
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

            // El local dueno del inventario es el empleado; la cuenta que
            // registró la venta puede ser ese empleado o uno de sus
            // vendedores.
            Integer idLocalVenta = venta.getEmpleado() != null
                    ? venta.getEmpleado().getIdUsuario()
                    : sesionActual.idUsuario();

            List<VentaDto> ventas = ventaServicio
                    .listarVentas(idEmpresa, idLocalDeLaSesion(), idVendedorDeLaSesion())
                    .stream()
                    .map(VentaDto::new)
                    .toList();

            ResumenVentasDto resumen = ventaServicio.obtenerResumen(
                    idEmpresa, idLocalDeLaSesion(), idVendedorDeLaSesion());

            Map<String, Object> respuesta = new LinkedHashMap<>();
            respuesta.put("success", true);
            respuesta.put("message", "Venta registrada correctamente");
            respuesta.put("venta", new VentaDto(venta));
            respuesta.put("ventas", ventas);
            respuesta.put("resumen", resumen);
            respuesta.put("productos",
                    inventarioServicio.listarPorLocal(idEmpresa, idLocalVenta));
            respuesta.put("resumenInventario",
                    inventarioServicio.obtenerResumenLocal(idEmpresa, idLocalVenta));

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

    /**
     * Local que se consulta: el propio empleado. El vendedor no filtra por
     * local, porque su alcance es su cuenta (ver {@link #idVendedorDeLaSesion()}).
     */
    private Integer idLocalDeLaSesion() {
        UsuarioSesion sesion = sesionActual.usuario();

        return sesion != null && sesion.esEmpleado()
                ? sesion.idUsuario()
                : null;
    }

    /** Vendedor de la sesión; la empresa y el empleado no se filtran por él. */
    private Integer idVendedorDeLaSesion() {
        UsuarioSesion sesion = sesionActual.usuario();

        return sesion != null && sesion.esVendedor()
                ? sesion.idUsuario()
                : null;
    }
}
