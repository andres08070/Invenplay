package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.Inventario;
import com.invenplay.demo.BD.ProductoInventarioDto;
import com.invenplay.demo.BD.ResultadoBarcodeDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.BarcodeServicio;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Búsqueda de productos por código de barras para el formulario del dashboard.
 */
@RestController
@RequestMapping("/api/productos")
public class Controlador_Productos {

    @Autowired
    private RepositorioInventario repositorioInventario;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private BarcodeServicio barcodeServicio;

    @Autowired
    private SesionActual sesionActual;

    /**
     * Busca primero en el inventario de la empresa y, si no existe,
     * consulta Open Food Facts para sugerir nombre, marca y categoría.
     */
    @GetMapping("/buscar")
    public ResponseEntity<?> buscar(@RequestParam String codigo,
                                    @RequestParam(required = false) Integer idUsuario) {

        String codigoBarras = codigo == null ? "" : codigo.trim();

        if (!codigoBarras.matches("\\d{8,14}")) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "El código de barras debe tener entre 8 y 14 dígitos"
            ));
        }

        Usuario empresa = empresaEfectiva(idUsuario);
        Integer idEmpresa = empresa.getIdUsuario();

        UsuarioSesion sesion = sesionActual.usuario();

        if (sesion == null || !"Empleado".equalsIgnoreCase(sesion.rol())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "success", false,
                            "codigo", "INVENTARIO_POR_LOCAL",
                            "message", "El inventario se consulta por local desde el panel de empresa"
                    ));
        }

        Integer idLocal = sesion.idUsuario();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("codigoBarras", codigoBarras);

        // 1. Si el producto ya está en el inventario del local, se repone.
        Optional<Inventario> local = repositorioInventario
                .findByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCodigoBarrasIgnoreCase(
                        idEmpresa, idLocal, codigoBarras);

        if (local.isPresent()) {
            respuesta.put("existe", true);
            respuesta.put("encontrado", true);
            respuesta.put("disponible", true);
            respuesta.put("origen", "inventario");
            respuesta.put("mensaje", "Este producto ya está registrado. Indica cuánta cantidad agregar.");
            respuesta.put("producto", new ProductoInventarioDto(local.get()));
            return ResponseEntity.ok(respuesta);
        }

        // 2. Si no está, se consulta Open Food Facts (con caché local).
        ResultadoBarcodeDto externo = barcodeServicio.buscar(codigoBarras);

        respuesta.put("existe", false);
        respuesta.put("encontrado", externo.isEncontrado());
        respuesta.put("disponible", externo.isDisponible());
        respuesta.put("origen", externo.getOrigen());
        respuesta.put("mensaje", externo.getMensaje());
        respuesta.put("sugerencia", externo.getSugerencia());

        return ResponseEntity.ok(respuesta);
    }

    private Usuario empresaEfectiva(Integer idSolicitado) {
        Integer id = sesionActual.empresaPermitida(idSolicitado);

        Usuario cuenta = repositorioUsuario.findConRelaciones(id)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado"));

        return cuenta.getEmpresa() != null ? cuenta.getEmpresa() : cuenta;
    }
}
