package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.BD.Inventario;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Servicio.AlmacenImagenes;
import com.invenplay.demo.config.SesionActual;
import com.invenplay.demo.config.UsuarioSesion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import java.time.Duration;
import java.util.Optional;

/**
 * Entrega las fotografías optimizadas de los productos.
 *
 * <p>Las imágenes no se publican como archivos estáticos: se sirven por
 * este controlador para comprobar en cada petición que la sesión puede ver
 * el producto. Así una empresa no puede leer la fotografía de otra
 * cambiando el id en la URL.</p>
 */
@RestController
@RequestMapping("/api/imagenes")
public class Controlador_Imagenes {

    private static final Logger log = LoggerFactory.getLogger(Controlador_Imagenes.class);

    private static final MediaType TIPO_WEBP = MediaType.parseMediaType("image/webp");

    @Autowired
    private RepositorioInventario repositorioInventario;

    @Autowired
    private AlmacenImagenes almacenImagenes;

    @Autowired
    private SesionActual sesionActual;

    @GetMapping("/producto/{idProducto}")
    public ResponseEntity<byte[]> producto(@PathVariable Integer idProducto,
                                           WebRequest peticion) {

        UsuarioSesion sesion = sesionActual.usuario();

        Inventario producto = repositorioInventario.findConRelaciones(idProducto)
                .orElse(null);

        if (producto == null) {
            return ResponseEntity.notFound().build();
        }

        if (!puedeVer(sesion, producto)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        String clave = producto.getImagenRuta();

        if (clave == null || clave.isBlank()) {
            return ResponseEntity.notFound().build();
        }

        Optional<byte[]> contenido = almacenImagenes.leer(clave);

        if (contenido.isEmpty()) {
            log.warn("El producto {} apunta a la fotografía {} y el archivo no existe",
                    idProducto, clave);
            return ResponseEntity.notFound().build();
        }

        String etag = "\"" + Integer.toHexString(clave.hashCode()) + "\"";

        if (peticion.checkNotModified(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
        }

        return ResponseEntity.ok()
                .eTag(etag)
                .contentType(TIPO_WEBP)
                .contentLength(contenido.get().length)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7))
                        .cachePrivate()
                        .immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(contenido.get());
    }

    /**
     * La empresa ve todas las fotografías de sus locales; el empleado y el
     * vendedor solo las del local con el que operan. El administrador puede
     * consultar cualquiera.
     */
    private boolean puedeVer(UsuarioSesion sesion, Inventario producto) {

        if (sesion.esAdministrador()) {
            return true;
        }

        if (producto.getUsuario() == null
                || !producto.getUsuario().getIdUsuario().equals(sesion.idEmpresa())) {
            return false;
        }

        if (sesion.esEmpresa()) {
            return true;
        }

        Integer idLocal = sesion.idLocal();

        return idLocal != null
                && producto.getEmpleado() != null
                && producto.getEmpleado().getIdUsuario().equals(idLocal);
    }
}
