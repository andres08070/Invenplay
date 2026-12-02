package com.invenplay.demo.Servicio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envía los correos de la aplicación por SMTP (Gmail).
 *
 * <p>La contraseña de aplicación nunca va en el código: se lee de
 * {@code MAIL_PASSWORD} (o del panel del servidor).</p>
 */
@Service
public class CorreoServicio {

    private static final Logger registro = LoggerFactory.getLogger(CorreoServicio.class);

    private final ObjectProvider<JavaMailSender> mailSender;

    @Value("${spring.mail.username:}")
    private String usuario;

    @Value("${spring.mail.password:}")
    private String clave;

    @Value("${app.mail.remitente:}")
    private String remitente;

    public CorreoServicio(ObjectProvider<JavaMailSender> mailSender) {
        this.mailSender = mailSender;
    }

    /** Indica si hay cuenta y contraseña configuradas. */
    public boolean configurado() {
        return !usuario.isBlank() && !clave.isBlank();
    }

    /**
     * Envía el código de recuperación.
     *
     * @throws IllegalStateException si el correo no está configurado o falla
     *                               el envío.
     */
    public void enviarCodigo(String destino, String codigo, int minutos) {

        if (!configurado()) {
            throw new IllegalStateException(
                    "El envío de correos no está configurado. Falta MAIL_PASSWORD.");
        }

        JavaMailSender sender = mailSender.getIfAvailable();

        if (sender == null) {
            throw new IllegalStateException(
                    "El servidor de correo no está disponible.");
        }

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente == null || remitente.isBlank()
                ? usuario
                : remitente);
        mensaje.setTo(destino);
        mensaje.setSubject("InvenPlay: código para cambiar tu contraseña");
        mensaje.setText(texto(codigo, minutos));

        try {
            sender.send(mensaje);
            registro.info("Código de recuperación enviado a {}", destino);

        } catch (RuntimeException error) {
            registro.error("No se pudo enviar el correo a {}: {}",
                    destino, error.getMessage());
            throw new IllegalStateException(
                    "No se pudo enviar el correo. Inténtalo más tarde.");
        }
    }

    private String texto(String codigo, int minutos) {
        return """
                Hola,

                Recibimos una solicitud para cambiar la contraseña de tu cuenta
                de InvenPlay.

                Tu código de verificación es:

                    %s

                Vence en %d minutos y solo se puede usar una vez.

                Si no fuiste tú, ignora este correo: tu contraseña sigue igual.

                — Equipo de InvenPlay
                """.formatted(codigo, minutos);
    }
}
