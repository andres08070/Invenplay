package com.invenplay.demo.Servicio;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Guarda las fotografías optimizadas en el disco del servidor.
 *
 * <p>Estructura: {@code <directorio>/<empresa>/<local>/<32 hex>.webp}. El
 * nombre lo genera el servidor (nunca el nombre original del archivo) y la
 * separación por empresa y local impide que dos negocios compartan
 * carpeta.</p>
 *
 * <p>En PostgreSQL solo se guarda la clave relativa
 * {@code empresa/local/archivo.webp}; nunca el archivo ni su contenido en
 * Base64.</p>
 */
@Component
public class AlmacenImagenes {

    /** Clave válida: dos segmentos numéricos y un nombre WebP generado por el servidor. */
    private static final Pattern CLAVE_VALIDA =
            Pattern.compile("^\\d{1,10}/\\d{1,10}/[0-9a-f]{32}\\.webp$");

    private static final Logger log = LoggerFactory.getLogger(AlmacenImagenes.class);

    private static final Set<PosixFilePermission> PERMISOS_CARPETA =
            PosixFilePermissions.fromString("rwxr-x---"); // 750
    private static final Set<PosixFilePermission> PERMISOS_ARCHIVO =
            PosixFilePermissions.fromString("rw-r-----"); // 640

    private final Path base;

    public AlmacenImagenes(@Value("${app.imagenes.directorio:imagenes}") String directorio) {

        if (directorio == null || directorio.isBlank()) {
            throw new IllegalStateException(
                    "Debes configurar el directorio de fotografías (app.imagenes.directorio)");
        }

        this.base = Paths.get(directorio).toAbsolutePath().normalize();
    }

    @PostConstruct
    void prepararDirectorio() {
        try {
            Files.createDirectories(base);
            aplicarPermisos(base, PERMISOS_CARPETA);
            log.info("Directorio de fotografías de producto: {}", base);
        } catch (IOException e) {
            log.error("No se pudo crear el directorio de fotografías {}: {}",
                    base, e.getMessage());
        }
    }

    public Path getBase() {
        return base;
    }

    /**
     * Escribe la imagen WebP y devuelve su clave relativa. Si la escritura
     * falla no deja archivos a medias: primero escribe un temporal y luego
     * lo mueve de forma atómica.
     */
    public String guardar(Integer idEmpresa, Integer idLocal, byte[] webp) {

        if (webp == null || webp.length == 0) {
            throw new AlmacenamientoImagenException("La imagen optimizada está vacía");
        }

        Path carpeta = base
                .resolve(segmento(idEmpresa))
                .resolve(segmento(idLocal))
                .normalize();

        if (!carpeta.startsWith(base)) {
            throw new IllegalArgumentException("Ruta de almacenamiento no válida");
        }

        String nombre = UUID.randomUUID().toString().replace("-", "") + ".webp";
        Path destino = carpeta.resolve(nombre);
        Path temporal = null;

        try {
            Files.createDirectories(carpeta);
            aplicarPermisos(carpeta, PERMISOS_CARPETA);

            temporal = Files.createTempFile(carpeta, ".subida-", ".tmp");
            Files.write(temporal, webp);
            aplicarPermisos(temporal, PERMISOS_ARCHIVO);

            try {
                Files.move(temporal, destino,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
            }

            return segmento(idEmpresa) + "/" + segmento(idLocal) + "/" + nombre;

        } catch (IOException e) {
            log.error("No se pudo guardar la fotografía en {}: {}", carpeta, e.getMessage());
            throw new AlmacenamientoImagenException(
                    "No se pudo guardar la fotografía en el servidor", e);

        } finally {
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException e) {
                    log.debug("No se pudo borrar el temporal {}", temporal, e);
                }
            }
        }
    }

    /** Lee una imagen guardada. Devuelve vacío si la clave no es válida o no existe. */
    public Optional<byte[]> leer(String clave) {

        Path archivo = rutaSegura(clave);

        if (archivo == null || !Files.isRegularFile(archivo)) {
            return Optional.empty();
        }

        try {
            return Optional.of(Files.readAllBytes(archivo));
        } catch (IOException e) {
            log.warn("No se pudo leer la fotografía {}: {}", clave, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Borra una imagen. No lanza excepción: un archivo que no se puede
     * borrar no debe romper una operación de inventario que ya se confirmó.
     */
    public boolean eliminar(String clave) {

        Path archivo = rutaSegura(clave);

        if (archivo == null) {
            log.warn("Se intentó borrar una ruta de imagen no válida: {}", clave);
            return false;
        }

        try {
            boolean borrada = Files.deleteIfExists(archivo);
            if (borrada && log.isDebugEnabled()) {
                log.debug("Fotografía eliminada: {}", archivo);
            }
            return borrada;
        } catch (IOException e) {
            log.warn("No se pudo borrar la fotografía {}: {}", clave, e.getMessage());
            return false;
        }
    }

    public boolean existe(String clave) {
        Path archivo = rutaSegura(clave);
        return archivo != null && Files.isRegularFile(archivo);
    }

    /**
     * Resuelve la clave relativa dentro del directorio base y comprueba que
     * el resultado no se escape de él. Aunque la ruta venga de la base de
     * datos, se valida de nuevo para descartar manipulaciones.
     */
    public Path rutaSegura(String clave) {

        if (clave == null || !CLAVE_VALIDA.matcher(clave).matches()) {
            return null;
        }

        Path ruta = base.resolve(clave).normalize();

        return ruta.startsWith(base) ? ruta : null;
    }

    private String segmento(Integer id) {
        if (id == null || id < 0) {
            return "0";
        }
        return String.valueOf(id);
    }

    private void aplicarPermisos(Path ruta, Set<PosixFilePermission> permisos) {
        try {
            Files.setPosixFilePermissions(ruta, EnumSet.copyOf(permisos));
        } catch (UnsupportedOperationException | IOException e) {
            // Windows u otros sistemas sin POSIX: se conservan los permisos
            // que aplique el sistema operativo.
            log.trace("No se pudieron aplicar permisos POSIX a {}", ruta);
        }
    }
}
