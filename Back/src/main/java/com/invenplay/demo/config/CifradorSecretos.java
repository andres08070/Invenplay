package com.invenplay.demo.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cifra y descifra secretos (llaves de la pasarela) con AES-GCM.
 *
 * <p>La clave se deriva de la contraseña de la base de datos, que ya es un
 * secreto obligatorio del despliegue y no vive en el repositorio. Así, un
 * respaldo de la base por sí solo no expone las llaves de Wompi: haría falta
 * también esa contraseña.</p>
 *
 * <p>Si la contraseña está vacía (por ejemplo en pruebas), el cifrado queda
 * deshabilitado y los valores se guardan como están; la aplicación sigue
 * funcionando y el panel avisa que el cifrado no está disponible.</p>
 */
@Component
public class CifradorSecretos {

    private static final Logger registro = LoggerFactory.getLogger(CifradorSecretos.class);

    private static final String PREFIJO = "enc:v1:";
    private static final String SAL = "invenplay|wompi|v1";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec clave;
    private final boolean disponible;

    public CifradorSecretos(@Value("${spring.datasource.password:}") String contrasenaBase) {

        String base = contrasenaBase == null ? "" : contrasenaBase;

        this.disponible = !base.isBlank();
        this.clave = new SecretKeySpec(sha256(SAL + base), "AES");
    }

    /** Indica si el cifrado está activo (hay contraseña de base de datos). */
    public boolean disponible() {
        return disponible;
    }

    /** Cifra un valor. Si el valor es nulo o vacío devuelve el mismo valor. */
    public String cifrar(String valor) {

        if (valor == null || valor.isBlank() || !disponible) {
            return valor;
        }

        try {
            byte[] iv = new byte[IV_BYTES];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(TAG_BITS, iv));

            byte[] cifrado = cipher.doFinal(valor.getBytes(StandardCharsets.UTF_8));

            byte[] salida = new byte[iv.length + cifrado.length];
            System.arraycopy(iv, 0, salida, 0, iv.length);
            System.arraycopy(cifrado, 0, salida, iv.length, cifrado.length);

            return PREFIJO + Base64.getEncoder().encodeToString(salida);

        } catch (Exception error) {
            // No se debe caer el guardado por un problema del cifrador: se
            // registra y se guarda tal cual (el panel avisa del estado).
            registro.error("No se pudo cifrar un secreto de pagos", error);
            return valor;
        }
    }

    /**
     * Descifra un valor guardado. Si no está cifrado lo devuelve igual.
     *
     * @return el valor claro, o {@code null} si no se pudo descifrar (por
     *         ejemplo, porque cambió la contraseña de la base).
     */
    public String descifrar(String valor) {

        if (valor == null || valor.isBlank()) {
            return valor;
        }

        if (!valor.startsWith(PREFIJO)) {
            return valor;
        }

        if (!disponible) {
            return null;
        }

        try {
            byte[] datos = Base64.getDecoder().decode(valor.substring(PREFIJO.length()));

            if (datos.length <= IV_BYTES) {
                return null;
            }

            byte[] iv = new byte[IV_BYTES];
            System.arraycopy(datos, 0, iv, 0, IV_BYTES);

            byte[] cuerpo = new byte[datos.length - IV_BYTES];
            System.arraycopy(datos, IV_BYTES, cuerpo, 0, cuerpo.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(TAG_BITS, iv));

            return new String(cipher.doFinal(cuerpo), StandardCharsets.UTF_8);

        } catch (Exception error) {
            registro.warn("No se pudo descifrar un secreto de pagos. "
                    + "¿Cambió la contraseña de la base de datos?");
            return null;
        }
    }

    /** Indica si el valor almacenado está cifrado con este formato. */
    public static boolean estaCifrado(String valor) {
        return valor != null && valor.startsWith(PREFIJO);
    }

    private static byte[] sha256(String texto) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("Java no tiene SHA-256 disponibles", error);
        }
    }
}
