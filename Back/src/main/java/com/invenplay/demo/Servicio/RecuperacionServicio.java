package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.RecuperacionContrasena;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioRecuperacion;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.SesionUnicaServicio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Recuperación de contraseña con un código de 6 dígitos enviado por correo.
 *
 * <p>El código se guarda con hash, vence a los 15 minutos, se usa una sola vez
 * y admite 5 intentos. Las respuestas no revelan si el correo existe.</p>
 */
@Service
public class RecuperacionServicio {

    private static final Logger registro =
            LoggerFactory.getLogger(RecuperacionServicio.class);

    private static final int INTENTOS_MAXIMOS = 5;
    private static final int POR_CORREO_POR_HORA = 5;
    private static final int POR_IP_POR_HORA = 10;

    private final RepositorioUsuario repositorioUsuario;
    private final RepositorioRecuperacion repositorioRecuperacion;
    private final ContrasenaServicio contrasenaServicio;
    private final SesionUnicaServicio sesionUnica;
    private final CorreoServicio correoServicio;
    private final SecureRandom aleatorio = new SecureRandom();

    @Value("${app.recuperacion.minutos:15}")
    private int minutosVigencia;

    public RecuperacionServicio(RepositorioUsuario repositorioUsuario,
                                RepositorioRecuperacion repositorioRecuperacion,
                                ContrasenaServicio contrasenaServicio,
                                SesionUnicaServicio sesionUnica,
                                CorreoServicio correoServicio) {
        this.repositorioUsuario = repositorioUsuario;
        this.repositorioRecuperacion = repositorioRecuperacion;
        this.contrasenaServicio = contrasenaServicio;
        this.sesionUnica = sesionUnica;
        this.correoServicio = correoServicio;
    }

    /**
     * Genera el código y lo envía. Si el correo no existe o se superó el
     * límite, termina sin error para no revelar información.
     */
    @Transactional
    public void solicitar(String correo, String ip) {

        String destino = correo == null ? "" : correo.trim().toLowerCase();

        if (!destino.contains("@") || destino.length() > 120) {
            throw new IllegalArgumentException("Escribe un correo electrónico válido");
        }

        OffsetDateTime haceUnaHora = OffsetDateTime.now().minusHours(1);

        if (ip != null
                && repositorioRecuperacion.countByIpAndFechaCreacionAfter(ip, haceUnaHora)
                        >= POR_IP_POR_HORA) {
            throw new IllegalStateException(
                    "Demasiadas solicitudes desde esta conexión. Inténtalo más tarde.");
        }

        Optional<Usuario> cuenta = repositorioUsuario.findByCorreoIgnoreCase(destino);

        if (cuenta.isEmpty()) {
            registro.info("Solicitud de recuperación para un correo no registrado");
            return;
        }

        Usuario usuario = cuenta.get();

        if (repositorioRecuperacion
                .countByUsuario_IdUsuarioAndFechaCreacionAfter(
                        usuario.getIdUsuario(), haceUnaHora) >= POR_CORREO_POR_HORA) {
            registro.info("Límite de códigos por hora alcanzado para el usuario {}",
                    usuario.getIdUsuario());
            return;
        }

        String codigo = generarCodigo();

        RecuperacionContrasena registroCodigo = new RecuperacionContrasena();
        registroCodigo.setUsuario(usuario);
        registroCodigo.setCodigoHash(contrasenaServicio.hashear(codigo));
        registroCodigo.setExpira(OffsetDateTime.now().plusMinutes(minutosVigencia));
        registroCodigo.setIp(ip);

        repositorioRecuperacion.save(registroCodigo);

        correoServicio.enviarCodigo(usuario.getCorreo(), codigo, minutosVigencia);
    }

    /**
     * Valida el código y cambia la contraseña. Cierra las sesiones abiertas.
     */
    @Transactional
    public void verificar(String correo, String codigo, String contrasena) {

        String destino = correo == null ? "" : correo.trim().toLowerCase();
        String clave = codigo == null ? "" : codigo.trim();

        Usuario usuario = repositorioUsuario.findByCorreoIgnoreCase(destino)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El código no es válido o ya venció"));

        RecuperacionContrasena registroCodigo = repositorioRecuperacion
                .findTopByUsuario_IdUsuarioAndUsadoFalseOrderByFechaCreacionDesc(
                        usuario.getIdUsuario())
                .orElseThrow(() -> new IllegalArgumentException(
                        "El código no es válido o ya venció"));

        if (registroCodigo.getExpira().isBefore(OffsetDateTime.now())) {
            registroCodigo.setUsado(true);
            repositorioRecuperacion.save(registroCodigo);
            throw new IllegalArgumentException("El código venció. Pide uno nuevo.");
        }

        if (registroCodigo.getIntentos() >= INTENTOS_MAXIMOS) {
            throw new IllegalArgumentException(
                    "Demasiados intentos. Pide un código nuevo.");
        }

        if (!contrasenaServicio.coincide(clave, registroCodigo.getCodigoHash())) {
            registroCodigo.setIntentos(registroCodigo.getIntentos() + 1);
            repositorioRecuperacion.save(registroCodigo);
            throw new IllegalArgumentException("El código no es correcto.");
        }

        PoliticaContrasena.validar(contrasena);

        usuario.setContrasena(contrasenaServicio.hashear(contrasena.trim()));
        repositorioUsuario.save(usuario);

        registroCodigo.setUsado(true);
        repositorioRecuperacion.save(registroCodigo);

        sesionUnica.cerrarSesionesDe(usuario.getIdUsuario());

        registro.info("Contraseña restablecida para el usuario {}",
                usuario.getIdUsuario());
    }

    private String generarCodigo() {
        return String.format("%06d", aleatorio.nextInt(1_000_000));
    }
}
