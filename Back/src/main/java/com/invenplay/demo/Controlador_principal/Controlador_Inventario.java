package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.Categoria;
import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.Inventario;
import com.invenplay.demo.BD.ProductoInventarioDto;
import com.invenplay.demo.BD.ProductoInventarioRequest;
import com.invenplay.demo.BD.ResumenInventarioDto;
import com.invenplay.demo.BD.UnidadMedida;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioCategoria;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioUnidadMedida;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.EmpresaUtil;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.config.SesionActual;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/inventario")
public class Controlador_Inventario {

    @Autowired
    private RepositorioInventario repositorioInventario;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private RepositorioEstado repositorioEstado;

    @Autowired
    private RepositorioCategoria repositorioCategoria;

    @Autowired
    private RepositorioUnidadMedida repositorioUnidadMedida;

    @Autowired
    private InventarioServicio inventarioServicio;

    @Autowired
    private SesionActual sesionActual;

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Lista los productos de la empresa junto con el resumen del dashboard.
     */
    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> listar(@PathVariable Integer idUsuario) {

        Usuario empresa = empresaEfectiva(idUsuario);
        Integer idEmpresa = empresa.getIdUsuario();

        List<ProductoInventarioDto> productos =
                inventarioServicio.listarPorUsuario(idEmpresa);

        Map<String, Object> datosEmpresa = new LinkedHashMap<>();
        datosEmpresa.put("nombre", empresa.getNombreEmpresa());
        datosEmpresa.put("nit", empresa.getNit());
        datosEmpresa.put("prefijo", EmpresaUtil.prefijo(
                empresa.getNit(), empresa.getIdUsuario()));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("empresa", datosEmpresa);
        respuesta.put("umbralStockBajo", inventarioServicio.getStockBajoMinimo());
        respuesta.put("resumen", inventarioServicio.obtenerResumen(idEmpresa));
        respuesta.put("productos", productos);

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Crea un producto nuevo o, si el código ya existe para la empresa,
     * suma la cantidad indicada al stock actual (entrada de inventario).
     */
    @PostMapping
    @Transactional
    public ResponseEntity<?> guardar(@RequestBody ProductoInventarioRequest request) {

        // La empresa y el usuario de auditoría se derivan de la sesión; los
        // ids que lleguen en el cuerpo no se usan para decidir el alcance.
        Usuario empresa = empresaEfectiva(request.getIdUsuario());
        Integer idEmpresa = empresa.getIdUsuario();
        Integer idUsuarioActual = sesionActual.idUsuario();

        request.setIdUsuario(idEmpresa);
        request.setIdUsuarioActual(idUsuarioActual);

        if (request.getCantidad() == null
                || request.getCantidad().compareTo(BigDecimal.ZERO) < 0) {
            return error("La cantidad debe ser igual o mayor a cero");
        }
        if (request.getCantidad().compareTo(new BigDecimal("999999999.99")) > 0) {
            return error("La cantidad es demasiado grande");
        }
        if (request.getCantidad().stripTrailingZeros().scale() > 2) {
            return error("La cantidad admite máximo 2 decimales");
        }
        if (esNegativo(request.getPrecioCompra()) || esNegativo(request.getPrecioVenta())) {
            return error("Los precios no pueden ser negativos");
        }

        // Código de barras: opcional, pero si viene debe ser un EAN/UPC válido.
        String codigoBarras = limpiar(request.getCodigoBarras());

        if (!esVacio(codigoBarras)) {
            codigoBarras = codigoBarras.replaceAll("\\s+", "");

            if (!codigoBarras.matches("\\d{8,14}")) {
                return error("El código de barras debe tener entre 8 y 14 dígitos");
            }
        }

        String codigo = limpiar(request.getCodigo());

        // El código de barras manda: si ya existe en la empresa, se repone ese producto.
        Optional<Inventario> existente = Optional.empty();

        if (!esVacio(codigoBarras)) {
            existente = repositorioInventario
                    .findByUsuario_IdUsuarioAndCodigoBarrasIgnoreCase(
                            idEmpresa, codigoBarras);
        }

        if (existente.isEmpty() && !esVacio(codigo)) {
            existente = repositorioInventario
                    .findByUsuario_IdUsuarioAndCodigoIgnoreCase(
                            idEmpresa, codigo);
        }

        boolean esNuevo = existente.isEmpty();

        if (esNuevo && esVacio(request.getNombre())) {
            return error("El nombre del producto es obligatorio");
        }

        // El SKU es automático. Si hay código de barras se usa NIT-código;
        // si no, se usa un consecutivo por empresa: NIT-000001.
        if (esNuevo && esVacio(codigo)) {
            codigo = generarSku(empresa, codigoBarras);
        }

        // La categoría debe pertenecer al catálogo de la lista desplegable.
        // Si viene vacía, el producto se guarda sin categoría.
        String categoriaSolicitada = limpiar(request.getCategoria());
        Categoria categoria = null;

        if (!esVacio(categoriaSolicitada)) {
            categoria = repositorioCategoria
                    .findByNombreIgnoreCase(categoriaSolicitada)
                    .orElse(null);

            if (categoria == null) {
                return error("La categoría \"" + categoriaSolicitada
                        + "\" no existe. Selecciona una de la lista.");
            }
        }

        // Unidad de medida: debe existir en el catálogo del desplegable
        String unidadSolicitada = limpiar(request.getUnidadMedida());
        UnidadMedida unidad = null;

        if (!esVacio(unidadSolicitada)) {
            unidad = repositorioUnidadMedida
                    .findByNombreIgnoreCase(unidadSolicitada)
                    .orElse(null);

            if (unidad == null) {
                return error("La unidad de medida \"" + unidadSolicitada
                        + "\" no existe. Selecciona una de la lista.");
            }
        }

        // El trigger de auditoría toma el usuario desde esta variable de sesión.
        // Se registra el empleado que ejecutó la acción cuando pertenece a la
        // empresa; si no, se registra la cuenta de la empresa.
        entityManager.createNativeQuery(
                        "SELECT set_config('app.id_usuario_actual', :id, true)")
                .setParameter("id", String.valueOf(idUsuarioActual))
                .getSingleResult();

        Inventario producto;
        String mensaje;

        if (esNuevo) {
            producto = new Inventario();
            producto.setUsuario(empresa);
            producto.setCodigo(codigo);
            producto.setCodigoBarras(esVacio(codigoBarras) ? null : codigoBarras);
            producto.setCantidad(BigDecimal.ZERO);
            producto.setUnidadMedida((unidad != null ? unidad : obtenerUnidad("Unidad")).getNombre());
            producto.setPrecioCompra(BigDecimal.ZERO);
            producto.setPrecioVenta(BigDecimal.ZERO);
            producto.setEstado(obtenerEstado(
                    request.getCantidad().compareTo(BigDecimal.ZERO) > 0 ? "Activo" : "Agotado"));
        } else {
            producto = existente.get();

            // Si el producto no tenía código de barras, se le asigna el escaneado.
            if (!esVacio(codigoBarras) && esVacio(producto.getCodigoBarras())) {
                producto.setCodigoBarras(codigoBarras);
            }

            String estadoActual = producto.getEstado() != null
                    ? producto.getEstado().getNombre()
                    : "";

            if (estadoActual.equalsIgnoreCase("Inactivo")
                    || estadoActual.equalsIgnoreCase("Descontinuado")) {
                return error("El producto está " + estadoActual.toLowerCase()
                        + " y no admite movimientos de inventario");
            }
        }

        // La unidad se define al crear el producto; al reponer se conserva la original
        UnidadMedida unidadProducto = obtenerUnidad(producto.getUnidadMedida());

        if (!unidadProducto.isPermiteDecimales() && tieneDecimales(request.getCantidad())) {
            return error("La unidad \"" + unidadProducto.getNombre()
                    + "\" no admite decimales. Ingresa una cantidad entera.");
        }

        // Datos del producto
        if (!esVacio(request.getNombre())) {
            producto.setNombre(request.getNombre().trim());
        }
        producto.setDescripcion(limpiar(request.getDescripcion()));
        producto.setCategoria(categoria != null ? categoria.getNombre() : null);
        producto.setPrecioCompra(request.getPrecioCompra() != null
                ? request.getPrecioCompra()
                : BigDecimal.ZERO);
        producto.setPrecioVenta(request.getPrecioVenta() != null
                ? request.getPrecioVenta()
                : BigDecimal.ZERO);

        // En un producto existente la cantidad se suma al stock actual
        producto.setCantidad(producto.getCantidad().add(request.getCantidad()));

        // Un producto agotado vuelve a estar activo cuando recibe stock
        if (producto.getCantidad().compareTo(BigDecimal.ZERO) > 0
                && producto.getEstado() != null
                && producto.getEstado().getNombre().equalsIgnoreCase("Agotado")) {
            producto.setEstado(obtenerEstado("Activo"));
        }

        repositorioInventario.saveAndFlush(producto);

        if (esNuevo) {
            mensaje = "Producto registrado correctamente";
        } else {
            mensaje = "Stock actualizado: +" + formatearCantidad(request.getCantidad())
                    + " " + unidadProducto.getAbreviatura() + " de " + producto.getNombre();
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", mensaje);
        respuesta.put("producto", new ProductoInventarioDto(producto));
        respuesta.put("umbralStockBajo", inventarioServicio.getStockBajoMinimo());
        respuesta.put("resumen", inventarioServicio.obtenerResumen(idEmpresa));
        respuesta.put("productos", inventarioServicio.listarPorUsuario(idEmpresa));

        return ResponseEntity.ok(respuesta);
    }

    private Estado obtenerEstado(String nombre) {
        return repositorioEstado.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el estado '" + nombre + "' en la base de datos"));
    }

    /**
     * Resuelve la empresa efectiva a partir de la sesión. Si el id pedido
     * no coincide con la empresa del usuario, la sesión rechaza la petición.
     * Un administrador puede consultar cualquier cuenta; si el id es de un
     * empleado se resuelve su empresa.
     */
    private Usuario empresaEfectiva(Integer idSolicitado) {
        Integer id = sesionActual.empresaPermitida(idSolicitado);

        Usuario cuenta = repositorioUsuario.findConRelaciones(id)
                .orElseThrow(() -> new java.util.NoSuchElementException(
                        "Usuario no encontrado"));

        return cuenta.getEmpresa() != null ? cuenta.getEmpresa() : cuenta;
    }

    private UnidadMedida obtenerUnidad(String nombre) {
        return repositorioUnidadMedida.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new IllegalStateException(
                        "No existe la unidad de medida '" + nombre + "' en la base de datos"));
    }

    /**
     * Genera el SKU de un producto nuevo:
     * - Con código de barras: NIT-7701234567890
     * - Sin código de barras: NIT-000001 (consecutivo de la secuencia)
     */
    private String generarSku(Usuario usuario, String codigoBarras) {

        String prefijo = EmpresaUtil.prefijo(usuario.getNit(), usuario.getIdUsuario());

        if (!esVacio(codigoBarras)) {
            return prefijo + "-" + codigoBarras;
        }

        for (int intento = 0; intento < 10; intento++) {
            Object valor = entityManager
                    .createNativeQuery("SELECT nextval('inventario_sku_seq')")
                    .getSingleResult();

            long secuencia = ((Number) valor).longValue();
            String candidato = prefijo + "-" + String.format("%06d", secuencia);

            if (repositorioInventario
                    .findByUsuario_IdUsuarioAndCodigoIgnoreCase(
                            usuario.getIdUsuario(), candidato)
                    .isEmpty()) {
                return candidato;
            }
        }

        throw new IllegalStateException("No se pudo generar un SKU único");
    }

    // Una cantidad tiene decimales si al quitar los ceros finales conserva escala
    private boolean tieneDecimales(BigDecimal cantidad) {
        return cantidad.stripTrailingZeros().scale() > 0;
    }

    // Muestra 2.5 como "2,5" y 10.000 como "10"
    private String formatearCantidad(BigDecimal cantidad) {
        return cantidad.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private boolean esVacio(String valor) {
        return valor == null || valor.isBlank();
    }

    private boolean esNegativo(BigDecimal valor) {
        return valor != null && valor.compareTo(BigDecimal.ZERO) < 0;
    }

    private String limpiar(String valor) {
        return valor == null ? null : valor.trim();
    }

    private ResponseEntity<?> error(String mensaje) {
        return ResponseEntity.badRequest().body(
                Map.of("success", false, "message", mensaje)
        );
    }
}
