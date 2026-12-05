package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.AjusteInventarioRequest;
import com.invenplay.demo.BD.Categoria;
import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.Inventario;
import com.invenplay.demo.BD.MovimientoInventario;
import com.invenplay.demo.BD.ProductoInventarioDto;
import com.invenplay.demo.BD.ProductoInventarioRequest;
import com.invenplay.demo.BD.ResumenInventarioDto;
import com.invenplay.demo.BD.UnidadMedida;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioCategoria;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioMovimientoInventario;
import com.invenplay.demo.Repositorio.RepositorioUnidadMedida;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Servicio.AlmacenamientoImagenException;
import com.invenplay.demo.Servicio.EmpresaUtil;
import com.invenplay.demo.Servicio.ImagenInvalidaException;
import com.invenplay.demo.Servicio.ImagenOcupadaException;
import com.invenplay.demo.Servicio.ImagenProductoServicio;
import com.invenplay.demo.Servicio.InventarioServicio;
import com.invenplay.demo.Servicio.ProcesadorImagen;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/inventario")
public class Controlador_Inventario {

    private static final Logger log = LoggerFactory.getLogger(Controlador_Inventario.class);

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
    private RepositorioMovimientoInventario repositorioMovimiento;

    @Autowired
    private InventarioServicio inventarioServicio;

    @Autowired
    private SesionActual sesionActual;

    @Autowired
    private ImagenProductoServicio imagenes;

    @Autowired
    private JsonMapper jsonMapper;

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Lista los productos del local junto con el resumen del dashboard.
     *
     * <p>El empleado ve su inventario. El vendedor ve el inventario del
     * empleado del que depende y solo puede vender, no modificarlo.</p>
     */
    @GetMapping("/{idUsuario}")
    public ResponseEntity<?> listar(@PathVariable Integer idUsuario) {

        Integer idLocal = idLocalActual();

        if (idLocal == null) {
            return inventarioSoloPorLocal();
        }

        Usuario empresa = empresaEfectiva(idUsuario);
        Integer idEmpresa = empresa.getIdUsuario();

        List<ProductoInventarioDto> productos =
                inventarioServicio.listarPorLocal(idEmpresa, idLocal);

        Map<String, Object> datosEmpresa = new LinkedHashMap<>();
        datosEmpresa.put("nombre", empresa.getNombreEmpresa());
        datosEmpresa.put("nit", empresa.getNit());
        datosEmpresa.put("prefijo", EmpresaUtil.prefijo(
                empresa.getNit(), empresa.getIdUsuario()));

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("empresa", datosEmpresa);
        respuesta.put("soloVentas",
                !sesionActual.usuario().puedeGestionarInventario());
        respuesta.put("umbralStockBajo", inventarioServicio.getStockBajoMinimo());
        respuesta.put("resumen",
                inventarioServicio.obtenerResumenLocal(idEmpresa, idLocal));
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
        return guardarProducto(request, null);
    }

    /**
     * Igual que {@code POST /api/inventario}, pero en una sola petición
     * multipart: el campo {@code datos} lleva el mismo JSON y {@code foto}
     * el archivo elegido por el usuario. La fotografía se valida y se
     * comprime antes de guardarse.
     */
    @PostMapping(value = "/con-imagen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<?> guardarConImagen(@RequestParam("datos") String datos,
                                              @RequestParam("foto") MultipartFile foto) {

        ProductoInventarioRequest request;

        try {
            request = jsonMapper.readValue(datos, ProductoInventarioRequest.class);
        } catch (RuntimeException e) {
            return error("Los datos del producto no son válidos");
        }

        if (request == null) {
            return error("Los datos del producto no son válidos");
        }

        ProcesadorImagen.ImagenOptimizada imagen = imagenes.procesar(foto);

        return guardarProducto(request, imagen);
    }

    private ResponseEntity<?> guardarProducto(ProductoInventarioRequest request,
                                              ProcesadorImagen.ImagenOptimizada imagen) {

        if (!sesionActual.usuario().puedeGestionarInventario()) {
            return sinPermisoInventario();
        }

        Integer idLocal = idLocalActual();

        if (idLocal == null) {
            return inventarioSoloPorLocal();
        }

        // La empresa y el usuario de auditoría se derivan de la sesión; los
        // ids que lleguen en el cuerpo no se usan para decidir el alcance.
        Usuario empresa = empresaEfectiva(request.getIdUsuario());
        Integer idEmpresa = empresa.getIdUsuario();
        Integer idUsuarioActual = sesionActual.idUsuario();

        Usuario local = repositorioUsuario.findConRelaciones(idLocal)
                .orElseThrow(() -> new java.util.NoSuchElementException(
                        "Local no encontrado"));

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
                    .findByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCodigoBarrasIgnoreCase(
                            idEmpresa, idLocal, codigoBarras);
        }

        if (existente.isEmpty() && !esVacio(codigo)) {
            existente = repositorioInventario
                    .findByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCodigoIgnoreCase(
                            idEmpresa, idLocal, codigo);
        }

        boolean esNuevo = existente.isEmpty();

        if (esNuevo && esVacio(request.getNombre())) {
            return error("El nombre del producto es obligatorio");
        }

        // El SKU es automático. Si hay código de barras se usa NIT-código;
        // si no, se usa un consecutivo por empresa: NIT-000001.
        if (esNuevo && esVacio(codigo)) {
            codigo = generarSku(empresa, idLocal, codigoBarras);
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
            producto.setEmpleado(local);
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

        // Fotografía: se guarda primero el archivo optimizado en el disco y
        // después la referencia en PostgreSQL. Si la transacción falla, el
        // archivo nuevo se elimina (ver ImagenProductoServicio).
        String imagenAnterior = producto.getImagenRuta();

        if (imagen != null) {
            String claveNueva = imagenes.almacenarEnTransaccion(imagen, idEmpresa, idLocal);
            producto.setImagenRuta(claveNueva);
        }

        repositorioInventario.saveAndFlush(producto);

        // La fotografía anterior solo se borra cuando el cambio ya quedó
        // confirmado en la base de datos y ningún otro producto la usa.
        if (imagen != null && imagenAnterior != null
                && !imagenAnterior.equals(producto.getImagenRuta())) {
            imagenes.eliminarCuandoSeConfirme(imagenAnterior);
        }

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
        respuesta.put("resumen",
                inventarioServicio.obtenerResumenLocal(idEmpresa, idLocal));
        respuesta.put("productos",
                inventarioServicio.listarPorLocal(idEmpresa, idLocal));

        if (imagen != null) {
            respuesta.put("imagenOptimizada", datosImagen(imagen));
        }

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Reemplaza la fotografía de un producto existente. La imagen anterior
     * se conserva hasta que la nueva está guardada y la referencia
     * actualizada.
     */
    @PostMapping(value = "/{idProducto}/imagen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<?> actualizarImagen(@PathVariable Integer idProducto,
                                              @RequestParam("foto") MultipartFile foto) {

        if (!sesionActual.usuario().puedeGestionarInventario()) {
            return sinPermisoInventario();
        }

        Integer idLocal = idLocalActual();

        if (idLocal == null) {
            return inventarioSoloPorLocal();
        }

        Integer idEmpresa = sesionActual.idEmpresa();

        Inventario producto = repositorioInventario.findConRelaciones(idProducto)
                .orElse(null);

        if (producto == null) {
            return error("El producto no existe");
        }
        if (!perteneceAlLocal(producto, idEmpresa, idLocal)) {
            return error("El producto no pertenece a tu local");
        }

        ProcesadorImagen.ImagenOptimizada imagen = imagenes.procesar(foto);
        String imagenAnterior = producto.getImagenRuta();
        String claveNueva = imagenes.almacenarEnTransaccion(imagen, idEmpresa, idLocal);

        producto.setImagenRuta(claveNueva);
        repositorioInventario.saveAndFlush(producto);

        if (imagenAnterior != null && !imagenAnterior.equals(claveNueva)) {
            imagenes.eliminarCuandoSeConfirme(imagenAnterior);
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Fotografía actualizada");
        respuesta.put("producto", new ProductoInventarioDto(producto));
        respuesta.put("imagenOptimizada", datosImagen(imagen));
        respuesta.put("umbralStockBajo", inventarioServicio.getStockBajoMinimo());
        respuesta.put("resumen",
                inventarioServicio.obtenerResumenLocal(idEmpresa, idLocal));
        respuesta.put("productos",
                inventarioServicio.listarPorLocal(idEmpresa, idLocal));

        return ResponseEntity.ok(respuesta);
    }

    /** Quita la fotografía de un producto. El archivo se borra tras el commit. */
    @DeleteMapping("/{idProducto}/imagen")
    @Transactional
    public ResponseEntity<?> quitarImagen(@PathVariable Integer idProducto) {

        if (!sesionActual.usuario().puedeGestionarInventario()) {
            return sinPermisoInventario();
        }

        Integer idLocal = idLocalActual();

        if (idLocal == null) {
            return inventarioSoloPorLocal();
        }

        Integer idEmpresa = sesionActual.idEmpresa();

        Inventario producto = repositorioInventario.findConRelaciones(idProducto)
                .orElse(null);

        if (producto == null) {
            return error("El producto no existe");
        }
        if (!perteneceAlLocal(producto, idEmpresa, idLocal)) {
            return error("El producto no pertenece a tu local");
        }

        String imagenAnterior = producto.getImagenRuta();
        producto.setImagenRuta(null);
        repositorioInventario.saveAndFlush(producto);

        if (imagenAnterior != null) {
            imagenes.eliminarCuandoSeConfirme(imagenAnterior);
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", "Fotografía eliminada");
        respuesta.put("producto", new ProductoInventarioDto(producto));
        respuesta.put("umbralStockBajo", inventarioServicio.getStockBajoMinimo());
        respuesta.put("resumen",
                inventarioServicio.obtenerResumenLocal(idEmpresa, idLocal));
        respuesta.put("productos",
                inventarioServicio.listarPorLocal(idEmpresa, idLocal));

        return ResponseEntity.ok(respuesta);
    }

    /**
     * Resta unidades o elimina un producto del local. Exige un motivo y lo
     * deja registrado en movimientos_inventario.
     */
    @PostMapping("/{idProducto}/ajuste")
    @Transactional
    public ResponseEntity<?> ajustar(@PathVariable Integer idProducto,
                                     @RequestBody AjusteInventarioRequest request) {

        if (!sesionActual.usuario().puedeGestionarInventario()) {
            return sinPermisoInventario();
        }

        Integer idLocal = idLocalActual();

        if (idLocal == null) {
            return inventarioSoloPorLocal();
        }

        Integer idEmpresa = sesionActual.idEmpresa();

        Inventario producto = repositorioInventario.findById(idProducto)
                .orElseThrow(() -> new java.util.NoSuchElementException(
                        "Producto no encontrado"));

        if (producto.getEmpleado() == null
                || !producto.getEmpleado().getIdUsuario().equals(idLocal)
                || !producto.getUsuario().getIdUsuario().equals(idEmpresa)) {
            return error("El producto no pertenece a tu local");
        }

        String motivo = limpiar(request.getMotivo());

        if (motivo == null || motivo.length() < 5) {
            return error("Escribe el motivo del ajuste (mínimo 5 caracteres)");
        }
        if (motivo.length() > 300) {
            motivo = motivo.substring(0, 300);
        }

        String tipo = request.getTipo() == null
                ? ""
                : request.getTipo().trim().toUpperCase();

        BigDecimal stock = producto.getCantidad() != null
                ? producto.getCantidad()
                : BigDecimal.ZERO;

        entityManager.createNativeQuery(
                        "SELECT set_config('app.id_usuario_actual', :id, true)")
                .setParameter("id", String.valueOf(idLocal))
                .getSingleResult();

        String mensaje;

        if ("RESTAR".equals(tipo)) {
            BigDecimal cantidad = request.getCantidad();

            if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
                return error("Indica cuántas unidades restar");
            }
            if (cantidad.stripTrailingZeros().scale() > 2) {
                return error("La cantidad admite máximo 2 decimales");
            }

            UnidadMedida unidadProducto = obtenerUnidad(producto.getUnidadMedida());

            if (unidadProducto == null) {
                return error("La unidad de medida del producto no es válida");
            }
            if (!unidadProducto.isPermiteDecimales()
                    && cantidad.stripTrailingZeros().scale() > 0) {
                return error("La unidad \"" + unidadProducto.getNombre()
                        + "\" no admite decimales. Resta una cantidad entera");
            }
            if (cantidad.compareTo(stock) > 0) {
                return error("No puedes restar más de lo disponible ("
                        + formatearCantidad(stock) + ")");
            }

            producto.setCantidad(stock.subtract(cantidad));

            if (producto.getCantidad().compareTo(BigDecimal.ZERO) == 0) {
                producto.setEstado(obtenerEstado("Agotado"));
            }

            repositorioInventario.saveAndFlush(producto);
            registrarMovimiento(producto, idEmpresa, idLocal,
                    "RESTAR", cantidad, motivo);

            mensaje = "Se restaron " + formatearCantidad(cantidad)
                    + " de " + producto.getNombre();

        } else if ("ELIMINAR".equals(tipo)) {
            registrarMovimiento(producto, idEmpresa, idLocal,
                    "ELIMINAR", stock, motivo);

            String imagenEliminada = producto.getImagenRuta();

            repositorioInventario.delete(producto);
            repositorioInventario.flush();

            // La fotografía se borra solo si el producto se eliminó de
            // verdad (después del commit) y ningún otro producto la usa.
            imagenes.eliminarCuandoSeConfirme(imagenEliminada);

            mensaje = "Producto eliminado. El motivo quedó registrado.";
        } else {
            return error("Tipo de ajuste no válido");
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("message", mensaje);
        respuesta.put("umbralStockBajo", inventarioServicio.getStockBajoMinimo());
        respuesta.put("resumen",
                inventarioServicio.obtenerResumenLocal(idEmpresa, idLocal));
        respuesta.put("productos",
                inventarioServicio.listarPorLocal(idEmpresa, idLocal));

        return ResponseEntity.ok(respuesta);
    }

    private void registrarMovimiento(Inventario producto, Integer idEmpresa,
                                     Integer idLocal, String tipo,
                                     BigDecimal cantidad, String motivo) {

        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setIdProducto(producto.getIdProducto());
        movimiento.setProductoCodigo(producto.getCodigo());
        movimiento.setProductoNombre(producto.getNombre());
        movimiento.setIdUsuario(idEmpresa);
        movimiento.setIdEmpleado(idLocal);
        movimiento.setTipo(tipo);
        movimiento.setCantidad(cantidad != null ? cantidad : BigDecimal.ZERO);
        movimiento.setMotivo(motivo);
        movimiento.setFecha(java.time.OffsetDateTime.now());

        repositorioMovimiento.save(movimiento);
    }

    private Estado obtenerEstado(String nombre) {        return repositorioEstado.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el estado '" + nombre + "' en la base de datos"));
    }

    /** El producto debe ser de la empresa de la sesión y del local actual. */
    private boolean perteneceAlLocal(Inventario producto, Integer idEmpresa, Integer idLocal) {
        return producto.getUsuario() != null
                && producto.getUsuario().getIdUsuario().equals(idEmpresa)
                && producto.getEmpleado() != null
                && producto.getEmpleado().getIdUsuario().equals(idLocal);
    }

    private Map<String, Object> datosImagen(ProcesadorImagen.ImagenOptimizada imagen) {

        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("ancho", imagen.ancho());
        datos.put("alto", imagen.alto());
        datos.put("formato", imagen.formatoEntrada().getEtiqueta());
        datos.put("bytesOriginales", imagen.bytesOriginales());
        datos.put("bytesFinales", imagen.bytesFinales());
        datos.put("ahorroPorcentaje", imagen.ahorroPorcentaje());

        return datos;
    }

    // ------------------------------------------------------------------
    // Errores de la subida de fotografías
    // ------------------------------------------------------------------

    @ExceptionHandler(ImagenInvalidaException.class)
    public ResponseEntity<?> imagenInvalida(ImagenInvalidaException e) {
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "codigo", "IMAGEN_INVALIDA",
                "message", e.getMessage()
        ));
    }

    @ExceptionHandler(ImagenOcupadaException.class)
    public ResponseEntity<?> imagenOcupada(ImagenOcupadaException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "success", false,
                "codigo", "IMAGEN_OCUPADA",
                "message", e.getMessage()
        ));
    }

    @ExceptionHandler(AlmacenamientoImagenException.class)
    public ResponseEntity<?> imagenNoGuardada(AlmacenamientoImagenException e) {
        log.error("No se pudo guardar la fotografía del producto: {}", e.getMessage(), e);

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "success", false,
                "codigo", "IMAGEN_NO_GUARDADA",
                "message", "No se pudo guardar la fotografía en el servidor. "
                        + "El producto y su fotografía anterior no se modificaron."
        ));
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
    private String generarSku(Usuario usuario, Integer idLocal, String codigoBarras) {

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
                    .findByUsuario_IdUsuarioAndEmpleado_IdUsuarioAndCodigoIgnoreCase(
                            usuario.getIdUsuario(), idLocal, candidato)
                    .isEmpty()) {
                return candidato;
            }
        }

        throw new IllegalStateException("No se pudo generar un SKU único");
    }

    /** Local (empleado o el empleado del vendedor) de la sesión. */
    private Integer idLocalActual() {
        UsuarioSesion sesion = sesionActual.usuario();

        if (sesion == null || !sesion.esLocal()) {
            return null;
        }

        return sesion.idLocal();
    }

    private ResponseEntity<?> inventarioSoloPorLocal() {
        return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                .body(Map.of(
                        "success", false,
                        "codigo", "INVENTARIO_POR_LOCAL",
                        "message", "El inventario se consulta por local desde el panel de empresa"
                ));
    }

    private ResponseEntity<?> soloVentas() {
        return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                .body(Map.of(
                        "success", false,
                        "codigo", "SOLO_VENTAS",
                        "message", "Tu rol solo permite registrar ventas y consultar reportes"
                ));
    }

    /** El vendedor recibe un mensaje distinto al de la empresa. */
    private ResponseEntity<?> sinPermisoInventario() {
        UsuarioSesion sesion = sesionActual.usuario();

        return sesion != null && sesion.esVendedor()
                ? soloVentas()
                : inventarioSoloPorLocal();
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
