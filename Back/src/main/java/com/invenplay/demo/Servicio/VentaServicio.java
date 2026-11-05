package com.invenplay.demo.Servicio;


import com.invenplay.demo.BD.Estado;
import com.invenplay.demo.BD.Inventario;
import com.invenplay.demo.BD.ResumenVentasDto;
import com.invenplay.demo.BD.UnidadMedida;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalle;
import com.invenplay.demo.BD.VentaItemRequest;
import com.invenplay.demo.BD.VentaRequest;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioUnidadMedida;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Repositorio.RepositorioVenta;
import com.invenplay.demo.config.ZonaHoraria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Service
public class VentaServicio {

    private static final BigDecimal CANTIDAD_MAXIMA = new BigDecimal("999999999.99");

    /** Valor de {@code idEmpleado} que significa "todas las ventas". */
    private static final int TODAS_LAS_VENTAS = 0;

    /** Ventas que devuelve el historial del panel. */
    private static final int VENTAS_RECIENTES = 50;

    @Autowired
    private RepositorioVenta repositorioVenta;

    @Autowired
    private RepositorioInventario repositorioInventario;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private RepositorioEstado repositorioEstado;

    @Autowired
    private RepositorioUnidadMedida repositorioUnidadMedida;

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Últimas 50 ventas de la empresa, o solo las de un local, de la más
     * reciente a la más antigua. {@code idLocal} NULL significa toda la
     * empresa.
     */
    @Transactional(readOnly = true)
    public List<Venta> listarVentas(Integer idEmpresa, Integer idLocal) {
        return repositorioVenta.buscarRecientes(
                idEmpresa, filtroLocal(idLocal), PageRequest.of(0, VENTAS_RECIENTES));
    }

    /** Zona del negocio: el día cambia a las 00:00 de Colombia, no en la del servidor. */
    @Autowired
    private ZonaHoraria zonaNegocio;

    /**
     * Totales del día y acumulados históricos de la empresa, o de un local.
     */
    public ResumenVentasDto obtenerResumen(Integer idEmpresa, Integer idLocal) {

        int local = filtroLocal(idLocal);

        LocalDate hoy = zonaNegocio.hoy();
        OffsetDateTime inicioDia = zonaNegocio.inicioDelDia(hoy);
        OffsetDateTime finDia = zonaNegocio.inicioDelDia(hoy.plusDays(1));

        long ventasHoy = repositorioVenta
                .contarEntre(idEmpresa, local, inicioDia, finDia);

        BigDecimal ingresosHoy = repositorioVenta
                .sumarTotalEntre(idEmpresa, local, inicioDia, finDia);

        BigDecimal ingresosTotales = repositorioVenta.sumarTotal(idEmpresa, local);

        return new ResumenVentasDto(ventasHoy, ingresosHoy, ingresosTotales);
    }

    /** 0 indica "todas las ventas de la empresa". */
    private int filtroLocal(Integer idLocal) {
        return idLocal != null ? idLocal : TODAS_LAS_VENTAS;
    }

    /**
     * Registra una venta completa: valida usuario, stock, unidad y precios,
     * descuenta el inventario y guarda la cabecera con sus líneas.
     *
     * @throws IllegalArgumentException con un mensaje listo para mostrar al
     *                                  usuario cuando la venta no es válida.
     */
    @Transactional
    public Venta registrar(VentaRequest request) {

        if (request == null || request.getIdUsuario() == null) {
            throw new IllegalArgumentException("El usuario es obligatorio");
        }

        List<VentaItemRequest> items = request.getItems();

        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Agrega al menos un producto a la venta");
        }
        if (items.size() > 100) {
            throw new IllegalArgumentException("Una venta admite máximo 100 productos");
        }

        Usuario usuario = repositorioUsuario.findByIdUsuario(request.getIdUsuario())
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        String rol = usuario.getRol() != null ? usuario.getRol().getNombre() : "";

        // Cada venta la registra un local (empleado). La cuenta de empresa
        // solo consulta el panel, no vende.
        if (!"Empleado".equalsIgnoreCase(rol) || usuario.getEmpresa() == null) {
            throw new IllegalArgumentException(
                    "Solo los locales registran ventas; el panel de empresa no vende");
        }

        Integer idEmpresa = usuario.getEmpresa().getIdUsuario();

        // Los productos se cargan dentro de la misma transacción para que dos
        // líneas del mismo producto compartan el stock ya descontado.
        Integer idUsuario = usuario.getIdUsuario();
        Venta venta = new Venta();
        // La empresa es la dueña de la venta; el local que la registra queda
        // como vendedor. Así la venta no se pierde si se elimina al empleado
        // y las consultas de la empresa no dependen de quién vendió.
        venta.setUsuario(usuario.getEmpresa());
        venta.setEmpleado(usuario);
        venta.setFecha(OffsetDateTime.now(zonaNegocio.zona()));
        BigDecimal total = BigDecimal.ZERO;

        for (VentaItemRequest item : items) {

            if (item == null || item.getIdProducto() == null) {
                throw new IllegalArgumentException("Cada producto debe tener un identificador");
            }

            Inventario producto = repositorioInventario.findById(item.getIdProducto())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Uno de los productos ya no existe en el inventario"));

            if (!producto.getUsuario().getIdUsuario().equals(idEmpresa)
                    || producto.getEmpleado() == null
                    || !producto.getEmpleado().getIdUsuario().equals(idUsuario)) {
                throw new IllegalArgumentException("El producto \""
                        + producto.getNombre() + "\" no pertenece a tu local");
            }

            String estado = producto.getEstado() != null
                    ? producto.getEstado().getNombre()
                    : "";

            if (estado.equalsIgnoreCase("Inactivo")
                    || estado.equalsIgnoreCase("Descontinuado")) {
                throw new IllegalArgumentException("El producto \"" + producto.getNombre()
                        + "\" está " + estado.toLowerCase() + " y no se puede vender");
            }

            BigDecimal cantidad = item.getCantidad();

            if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "La cantidad de \"" + producto.getNombre() + "\" debe ser mayor a cero");
            }
            if (cantidad.compareTo(CANTIDAD_MAXIMA) > 0) {
                throw new IllegalArgumentException(
                        "La cantidad de \"" + producto.getNombre() + "\" es demasiado grande");
            }
            if (cantidad.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException(
                        "La cantidad de \"" + producto.getNombre() + "\" admite máximo 2 decimales");
            }

            UnidadMedida unidad = repositorioUnidadMedida
                    .findByNombreIgnoreCase(producto.getUnidadMedida())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "La unidad de medida de \"" + producto.getNombre()
                                    + "\" no es válida"));

            if (!unidad.isPermiteDecimales() && tieneDecimales(cantidad)) {
                throw new IllegalArgumentException("La unidad \"" + unidad.getNombre()
                        + "\" no admite decimales. Vende una cantidad entera de \""
                        + producto.getNombre() + "\"");
            }

            BigDecimal stock = producto.getCantidad() != null
                    ? producto.getCantidad()
                    : BigDecimal.ZERO;

            if (cantidad.compareTo(stock) > 0) {
                throw new IllegalArgumentException("No hay stock suficiente de \""
                        + producto.getNombre() + "\". Disponible: "
                        + formatearCantidad(stock) + " " + producto.getUnidadMedida());
            }

            // Si no se envía precio, se usa el precio de venta del producto.
            BigDecimal precio = item.getPrecioUnitario() != null
                    ? item.getPrecioUnitario()
                    : producto.getPrecioVenta();

            if (precio == null) {
                precio = BigDecimal.ZERO;
            }
            if (precio.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(
                        "El precio de \"" + producto.getNombre() + "\" no puede ser negativo");
            }

            precio = precio.setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = precio.multiply(cantidad).setScale(2, RoundingMode.HALF_UP);

            BigDecimal costo = producto.getPrecioCompra() != null
                    ? producto.getPrecioCompra()
                    : BigDecimal.ZERO;

            VentaDetalle detalle = new VentaDetalle();
            detalle.setProducto(producto);
            detalle.setCodigo(producto.getCodigo());
            detalle.setNombre(producto.getNombre());
            detalle.setUnidadMedida(producto.getUnidadMedida());
            detalle.setCategoria(producto.getCategoria());
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(precio);
            detalle.setCostoUnitario(costo.setScale(2, RoundingMode.HALF_UP));
            detalle.setSubtotal(subtotal);
            venta.agregarDetalle(detalle);

            // Descuenta el stock y actualiza el estado del producto
            BigDecimal nuevoStock = stock.subtract(cantidad);
            producto.setCantidad(nuevoStock);

            if (nuevoStock.compareTo(BigDecimal.ZERO) == 0) {
                producto.setEstado(obtenerEstado("Agotado"));
            } else if (estado.equalsIgnoreCase("Agotado")) {
                producto.setEstado(obtenerEstado("Activo"));
            }

            total = total.add(subtotal);
        }

        venta.setTotal(total.setScale(2, RoundingMode.HALF_UP));

        // El trigger de auditoría registra los cambios de stock con el usuario
        // que realizó la venta (el empleado, si pertenece a la empresa).
        entityManager.createNativeQuery(
                        "SELECT set_config('app.id_usuario_actual', :id, true)")
                .setParameter("id", String.valueOf(
                        resolverUsuarioAuditoria(idEmpresa, request.getIdUsuarioActual())))
                .getSingleResult();

        return repositorioVenta.saveAndFlush(venta);
    }

    /**
     * Solo se acepta como responsable de auditoría al usuario de la sesión si
     * es la empresa dueña de los datos o un empleado asociado a ella.
     */
    private Integer resolverUsuarioAuditoria(Integer idEmpresa, Integer idUsuarioActual) {
        if (idUsuarioActual == null) {
            return idEmpresa;
        }

        return repositorioUsuario.findByIdUsuario(idUsuarioActual)
                .filter(usuario -> usuario.getIdUsuario().equals(idEmpresa)
                        || (usuario.getEmpresa() != null
                                && usuario.getEmpresa().getIdUsuario().equals(idEmpresa)))
                .map(Usuario::getIdUsuario)
                .orElse(idEmpresa);
    }

    private Estado obtenerEstado(String nombre) {
        return repositorioEstado.findByNombreIgnoreCase(nombre)
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el estado '" + nombre + "' en la base de datos"));
    }

    private boolean tieneDecimales(BigDecimal cantidad) {
        return cantidad.stripTrailingZeros().scale() > 0;
    }

    private String formatearCantidad(BigDecimal cantidad) {
        return cantidad.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
