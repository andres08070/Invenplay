package com.invenplay.demo.Servicio;

import com.invenplay.demo.Repositorio.RepositorioInventario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Coordina el procesamiento de la fotografía con la transacción del
 * inventario.
 *
 * <p>Las reglas son deliberadamente conservadoras:</p>
 * <ul>
 *   <li>El archivo nuevo se escribe antes de actualizar la referencia en
 *       PostgreSQL, para no dejar un producto apuntando a un archivo que no
 *       existe.</li>
 *   <li>Si la transacción falla, el archivo nuevo se borra.</li>
 *   <li>El archivo anterior solo se borra <b>después del commit</b> y solo
 *       si ningún otro producto lo usa.</li>
 * </ul>
 */
@Service
public class ImagenProductoServicio {

    private static final Logger log = LoggerFactory.getLogger(ImagenProductoServicio.class);

    private final ProcesadorImagen procesador;
    private final AlmacenImagenes almacen;
    private final RepositorioInventario repositorioInventario;

    public ImagenProductoServicio(ProcesadorImagen procesador,
                                  AlmacenImagenes almacen,
                                  RepositorioInventario repositorioInventario) {
        this.procesador = procesador;
        this.almacen = almacen;
        this.repositorioInventario = repositorioInventario;
    }

    public ProcesadorImagen getProcesador() {
        return procesador;
    }

    public AlmacenImagenes getAlmacen() {
        return almacen;
    }

    /** Valida y comprime el archivo recibido. */
    public ProcesadorImagen.ImagenOptimizada procesar(MultipartFile archivo) {

        if (archivo == null || archivo.isEmpty()) {
            throw new ImagenInvalidaException("Selecciona una fotografía para el producto");
        }
        if (archivo.getSize() > procesador.getMaxBytes()) {
            throw new ImagenInvalidaException("La fotografía supera el límite de "
                    + (procesador.getMaxBytes() / (1024 * 1024)) + " MB");
        }

        byte[] original;

        try {
            original = archivo.getBytes();
        } catch (IOException e) {
            throw new ImagenInvalidaException(
                    "No se pudo leer el archivo enviado. Inténtalo de nuevo");
        }

        return procesador.procesar(original);
    }

    /**
     * Guarda el WebP en disco y devuelve su clave relativa. Si la
     * transacción en curso se revierte, el archivo se elimina.
     */
    public String almacenarEnTransaccion(ProcesadorImagen.ImagenOptimizada imagen,
                                         Integer idEmpresa,
                                         Integer idLocal) {

        String clave = almacen.guardar(idEmpresa, idLocal, imagen.bytes());

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int estado) {
                            if (estado != STATUS_COMMITTED) {
                                log.warn("Transacción revertida: se borra la fotografía nueva {}",
                                        clave);
                                almacen.eliminar(clave);
                            }
                        }
                    });
        } else {
            log.warn("Se guardó la fotografía {} fuera de una transacción", clave);
        }

        return clave;
    }

    /**
     * Elimina un archivo cuando la transacción confirma y nadie más lo
     * referencia. Se usa para reemplazar o quitar fotografías sin perder la
     * anterior si algo falla antes del commit.
     */
    public void eliminarCuandoSeConfirme(String clave) {

        if (clave == null || clave.isBlank()) {
            return;
        }

        Runnable tarea = () -> {
            try {
                if (repositorioInventario.countByImagenRuta(clave) == 0) {
                    almacen.eliminar(clave);
                } else {
                    log.info("La fotografía {} sigue en uso por otro producto: no se borra",
                            clave);
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo comprobar el uso de la fotografía {}: {}",
                        clave, e.getMessage());
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            tarea.run();
                        }
                    });
        } else {
            tarea.run();
        }
    }

    /**
     * Igual que {@link #eliminarCuandoSeConfirme(String)} pero para muchos
     * archivos a la vez (por ejemplo, al eliminar una empresa con cientos de
     * productos). Se registra una sola sincronización y se comprueba el uso
     * con una única consulta.
     */
    public void eliminarVariasCuandoSeConfirme(java.util.List<String> claves) {

        if (claves == null || claves.isEmpty()) {
            return;
        }

        java.util.List<String> archivos = claves.stream()
                .filter(clave -> clave != null && !clave.isBlank())
                .distinct()
                .toList();

        if (archivos.isEmpty()) {
            return;
        }

        Runnable tarea = () -> {
            try {
                java.util.Set<String> enUso = new java.util.HashSet<>(
                        repositorioInventario.findImagenesEnUso(archivos));

                archivos.stream()
                        .filter(clave -> !enUso.contains(clave))
                        .forEach(almacen::eliminar);

            } catch (RuntimeException e) {
                log.warn("No se pudieron borrar las fotografías de la cuenta: {}",
                        e.getMessage());
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            tarea.run();
                        }
                    });
        } else {
            tarea.run();
        }
    }
}
