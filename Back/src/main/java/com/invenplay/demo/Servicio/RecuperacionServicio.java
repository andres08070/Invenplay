package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;
import java.io.UnsupportedEncodingException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/**
 * Recuperación de contraseña mediante un enlace de un solo uso enviado por
 * correo electrónico.
 *
 * El enlace contiene un token aleatorio que se guarda en memoria junto con la
 * cuenta y la contraseña que tenía al momento de solicitarlo. Al abrirlo, el
 * usuario define su nueva contraseña y el token queda invalidado.
 */
@Service
public class RecuperacionServicio {

    /** Minutos durante los que el enlace de recuperación es válido. */
    public static final int EXPIRACION_MINUTOS = 30;

    /** Longitud mínima aceptada para la nueva contraseña. */
    private static final int LONGITUD_MINIMA_CONTRASENA = 6;

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ContrasenaServicio contrasenaServicio;

    @Value("${spring.mail.username}")
    private String remitente;

    @Value("${app.frontend.url:http://localhost:5500}")
    private String frontendUrl;

    /** Enlaces vigentes: token -> datos de la solicitud. */
    private final Map<String, Solicitud> solicitudes = new ConcurrentHashMap<>();

    /**
     * Genera un enlace de recuperación y lo envía por correo. El enlace es
     * válido durante {@link #EXPIRACION_MINUTOS} minutos y solo puede usarse
     * una vez.
     *
     * Si el correo no existe no se lanza ningún error: la respuesta es la
     * misma para no revelar qué cuentas están registradas.
     */
    public void enviarRecuperacion(String correo) {
        if (correo == null || correo.isBlank()) {
            throw new IllegalArgumentException("Correo obligatorio");
        }

        String normalizado = correo.trim().toLowerCase();
        Optional<Usuario> usuario = repositorioUsuario.findByCorreoIgnoreCase(normalizado);
        if (usuario.isEmpty()) {
            return;
        }

        Usuario datos = usuario.get();
        String token = generarToken();
        String url = urlRestablecer(token);
        LocalDateTime ahora = LocalDateTime.now();

        // Limpia enlaces vencidos y deja un solo enlace vigente por cuenta.
        solicitudes.entrySet().removeIf(entrada ->
                entrada.getValue().expira.isBefore(ahora)
                || entrada.getValue().correo.equalsIgnoreCase(normalizado));

        solicitudes.put(token, new Solicitud(
                datos.getIdUsuario(),
                datos.getCorreo(),
                datos.getContrasena(),
                ahora.plusMinutes(EXPIRACION_MINUTOS)));

        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");
            helper.setFrom(remitente, "InvenPlay");
            helper.setTo(datos.getCorreo());
            helper.setSubject("Restablece tu contraseña de InvenPlay");
            helper.setText(textoPlano(datos, url), html(datos, url));
            helper.addInline("logoInvenPlay",
                    new ClassPathResource("email/logo-invenplay.png"), "image/png");
            mailSender.send(mensaje);
        } catch (MessagingException | UnsupportedEncodingException e) {
            solicitudes.remove(token);
            throw new IllegalStateException("No se pudo preparar el correo de recuperación", e);
        } catch (MailException e) {
            solicitudes.remove(token);
            throw e;
        }
    }

    /**
     * Valida el token y guarda la nueva contraseña. El token se retira antes
     * de guardar para que no pueda reutilizarse.
     */
    @Transactional
    public void restablecer(String token, String nuevaContrasena) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("El enlace de recuperación no es válido");
        }

        String limpia = nuevaContrasena == null ? "" : nuevaContrasena.trim();
        if (limpia.isEmpty()) {
            throw new IllegalArgumentException("Debes ingresar la nueva contraseña");
        }
        if (limpia.length() < LONGITUD_MINIMA_CONTRASENA) {
            throw new IllegalArgumentException(
                    "La contraseña debe tener al menos "
                    + LONGITUD_MINIMA_CONTRASENA + " caracteres");
        }

        // Se retira de inmediato para que el enlace no pueda usarse dos veces.
        Solicitud solicitud = solicitudes.remove(token.trim());
        if (solicitud == null) {
            throw new IllegalArgumentException("El enlace no es válido o ya fue utilizado");
        }
        if (solicitud.expira.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("El enlace expiró. Solicita uno nuevo");
        }

        Optional<Usuario> usuario = repositorioUsuario.findByIdUsuario(solicitud.idUsuario);
        if (usuario.isEmpty()) {
            throw new IllegalArgumentException("La cuenta asociada al enlace ya no existe");
        }

        Usuario datos = usuario.get();
        // Si la contraseña cambió después de solicitar el enlace, se invalida
        // para no sobrescribir un cambio hecho por el titular.
        if (!datos.getContrasena().equals(solicitud.claveAnterior)) {
            throw new IllegalArgumentException(
                    "El enlace ya no es válido porque la contraseña cambió. Solicita uno nuevo");
        }
        if (contrasenaServicio.coincide(limpia, datos.getContrasena())) {
            throw new IllegalArgumentException(
                    "La nueva contraseña debe ser diferente a la actual");
        }

        registrarUsuarioAuditoria(datos.getIdUsuario());
        datos.setContrasena(contrasenaServicio.hashear(limpia));
        repositorioUsuario.saveAndFlush(datos);
    }

    private String generarToken() {
        return UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }

    private String urlRestablecer(String token) {
        String base = frontendUrl == null ? "" : frontendUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/Restablecer.html?token=" + token;
    }

    private String nombreVisible(Usuario usuario) {
        String nombre = usuario.getNombreEmpresa();
        return (nombre == null || nombre.isBlank()) ? "usuario" : nombre.trim();
    }

    private String textoPlano(Usuario usuario, String url) {
        return "Hola, " + nombreVisible(usuario) + ":\n\n"
                + "Recibimos una solicitud para restablecer la contraseña de tu "
                + "cuenta de InvenPlay asociada al correo " + usuario.getCorreo() + ".\n\n"
                + "Abre este enlace para crear una nueva contraseña:\n"
                + url + "\n\n"
                + "El enlace es válido por " + EXPIRACION_MINUTOS + " minutos y "
                + "solo puede usarse una vez.\n\n"
                + "Si no solicitaste este cambio, ignora este correo: tu contraseña "
                + "actual seguirá funcionando y el enlace dejará de ser válido al "
                + "cumplirse el tiempo indicado.\n\n"
                + "Equipo InvenPlay\n";
    }

    private String html(Usuario usuario, String url) {
        String nombre = HtmlUtils.htmlEscape(nombreVisible(usuario));
        String correo = HtmlUtils.htmlEscape(usuario.getCorreo());
        String urlHtml = HtmlUtils.htmlEscape(url);

        return """
                <!DOCTYPE html>
                <html lang="es" xmlns="http://www.w3.org/1999/xhtml">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <meta name="x-apple-disable-message-reformatting">
                  <title>Restablece tu contraseña de InvenPlay</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4eaf0;">
                  <div style="display:none;font-size:1px;color:#f4eaf0;line-height:1px;max-height:0;max-width:0;opacity:0;overflow:hidden;">
                    El enlace para restablecer tu contraseña de InvenPlay vence en {{MINUTOS}} minutos.
                  </div>
                  <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:#f4eaf0;">
                    <tr>
                      <td align="center" style="padding:32px 12px;">
                        <table role="presentation" width="600" cellpadding="0" cellspacing="0" border="0" style="width:100%;max-width:600px;background-color:#ffffff;border-radius:18px;overflow:hidden;box-shadow:0 12px 32px rgba(74,25,66,0.12);">
                          <tr>
                            <td style="background-color:#4a1942;background-image:linear-gradient(135deg,#4a1942 0%,#8b1a4a 55%,#c70039 100%);padding:30px 36px;">
                              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
                                <tr>
                                  <td width="64" valign="middle">
                                    <img src="cid:logoInvenPlay" width="58" height="58" alt="InvenPlay" style="display:block;border:0;outline:none;text-decoration:none;">
                                  </td>
                                  <td valign="middle" style="padding-left:14px;">
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:26px;line-height:30px;font-weight:700;color:#ffffff;letter-spacing:0.3px;">InvenPlay</div>
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:12px;line-height:16px;color:#f7d9e7;padding-top:2px;">Soluciones Innovadoras</div>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:36px 36px 8px 36px;">
                              <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:21px;line-height:27px;font-weight:700;color:#4a1942;">Hola, {{NOMBRE}}</div>
                              <p style="margin:14px 0 0 0;font-family:'Segoe UI',Arial,sans-serif;font-size:15px;line-height:23px;color:#5a4657;">
                                Recibimos una solicitud para restablecer la contraseña de tu cuenta de InvenPlay asociada al correo
                                <strong style="color:#4a1942;">{{CORREO}}</strong>.
                              </p>
                              <p style="margin:12px 0 0 0;font-family:'Segoe UI',Arial,sans-serif;font-size:15px;line-height:23px;color:#5a4657;">
                                Haz clic en el botón para crear una nueva contraseña. Por seguridad, el enlace vence en
                                <strong style="color:#4a1942;">{{MINUTOS}} minutos</strong> y solo puede usarse una vez.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:26px 36px 6px 36px;">
                              <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                                <tr>
                                  <td align="center" bgcolor="#c70039" style="border-radius:10px;background-color:#c70039;">
                                    <a href="{{URL}}" target="_blank" style="display:inline-block;padding:14px 34px;font-family:'Segoe UI',Arial,sans-serif;font-size:15px;line-height:18px;font-weight:700;color:#ffffff;text-decoration:none;border-radius:10px;">Restablecer contraseña</a>
                                  </td>
                                </tr>
                              </table>
                              <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:11px;line-height:16px;color:#a08b99;padding-top:10px;">
                                Si el botón no funciona, copia este enlace:
                                <a href="{{URL}}" style="color:#8b1a4a;text-decoration:underline;word-break:break-all;">{{URL}}</a>
                              </div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:26px 36px 0 36px;">
                              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:#faf5f7;border-left:4px solid #ffc300;border-radius:0 10px 10px 0;">
                                <tr>
                                  <td style="padding:16px 20px;">
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:13px;line-height:18px;font-weight:700;color:#4a1942;padding-bottom:6px;">Qué va a pasar</div>
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:13px;line-height:21px;color:#5a4657;">
                                      1. Abre el enlace y escribe tu nueva contraseña.<br>
                                      2. Confírmala para guardar el cambio.<br>
                                      3. Inicia sesión con tu nueva contraseña y tu rol habitual.
                                    </div>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:20px 36px 0 36px;">
                              <p style="margin:0;font-family:'Segoe UI',Arial,sans-serif;font-size:13px;line-height:20px;color:#7a6a76;">
                                <strong style="color:#4a1942;">Importante:</strong> si no solicitaste este cambio, puedes ignorar este correo. Tu contraseña actual seguirá funcionando y el enlace dejará de ser válido al cumplirse el tiempo indicado.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:28px 36px 30px 36px;">
                              <div style="border-top:1px solid #e8d5e0;padding-top:18px;font-family:'Segoe UI',Arial,sans-serif;font-size:11px;line-height:17px;color:#a08b99;text-align:center;">
                                InvenPlay · Sistema de gestión de inventario y ventas<br>
                                Este es un correo automático, no respondas a este mensaje.
                              </div>
                            </td>
                          </tr>
                        </table>
                        <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:10px;line-height:15px;color:#b39fae;padding-top:16px;text-align:center;">
                          © 2026 InvenPlay. Todos los derechos reservados.
                        </div>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """
                .replace("{{NOMBRE}}", nombre)
                .replace("{{CORREO}}", correo)
                .replace("{{MINUTOS}}", String.valueOf(EXPIRACION_MINUTOS))
                .replace("{{URL}}", urlHtml);
    }

    /**
     * El trigger de auditoría toma el usuario desde esta variable de sesión
     * para registrar el cambio de contraseña.
     */
    private void registrarUsuarioAuditoria(Integer idUsuario) {
        entityManager.createNativeQuery(
                        "SELECT set_config('app.id_usuario_actual', :id, true)")
                .setParameter("id", String.valueOf(idUsuario))
                .getSingleResult();
    }

    private static class Solicitud {
        private final Integer idUsuario;
        private final String correo;
        private final String claveAnterior;
        private final LocalDateTime expira;

        Solicitud(Integer idUsuario, String correo, String claveAnterior, LocalDateTime expira) {
            this.idUsuario = idUsuario;
            this.correo = correo;
            this.claveAnterior = claveAnterior;
            this.expira = expira;
        }
    }
}
