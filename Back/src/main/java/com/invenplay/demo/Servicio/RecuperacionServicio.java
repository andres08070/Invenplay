package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Recuperación de contraseña mediante una contraseña temporal enviada por
 * correo electrónico.
 *
 * La contraseña temporal no se guarda en la base de datos hasta que el
 * usuario la usa para iniciar sesión. Así, si alguien solicita un cambio
 * para un correo ajeno, la contraseña real del titular no se modifica.
 */
@Service
public class RecuperacionServicio {

    /** Minutos durante los que la contraseña temporal es válida. */
    public static final int EXPIRACION_MINUTOS = 30;

    private static final char[] LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final char[] DIGITOS = "23456789".toCharArray();
    private static final SecureRandom AZAR = new SecureRandom();

    @Autowired
    private RepositorioUsuario repositorioUsuario;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String remitente;

    @Value("${app.frontend.url:http://localhost:5500}")
    private String frontendUrl;

    /**
     * Solicitudes vigentes: correo normalizado -> contraseña temporal.
     * Se guarda también la contraseña que tenía el usuario al momento de
     * solicitarla para invalidar la temporal si alguien la cambia antes.
     */
    private final Map<String, Temporal> temporales = new ConcurrentHashMap<>();

    /**
     * Genera una contraseña temporal, la envía por correo y la deja vigente
     * durante {@link #EXPIRACION_MINUTOS} minutos.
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
        String clave = generarContrasenaTemporal();
        temporales.put(normalizado, new Temporal(
                clave, datos.getContrasena(),
                LocalDateTime.now().plusMinutes(EXPIRACION_MINUTOS)));

        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");
            helper.setFrom(remitente, "InvenPlay");
            helper.setTo(datos.getCorreo());
            helper.setSubject("Tu contraseña temporal de InvenPlay");
            helper.setText(textoPlano(datos, clave), html(datos, clave));
            helper.addInline("logoInvenPlay",
                    new ClassPathResource("email/logo-invenplay.png"), "image/png");
            mailSender.send(mensaje);
        } catch (MessagingException | UnsupportedEncodingException e) {
            temporales.remove(normalizado);
            throw new IllegalStateException("No se pudo preparar el correo de recuperación", e);
        } catch (MailException e) {
            temporales.remove(normalizado);
            throw e;
        }
    }

    /**
     * Comprueba si la contraseña corresponde a una temporal vigente. Si es
     * así, la guarda como contraseña del usuario y consume la temporal.
     *
     * @return {@code true} si la contraseña temporal era válida y ya quedó
     *         aplicada a la cuenta.
     */
    public boolean consumirTemporal(String correo, String contrasena) {
        if (correo == null || contrasena == null) {
            return false;
        }

        String normalizado = correo.trim().toLowerCase();
        Temporal temporal = temporales.get(normalizado);
        if (temporal == null || !temporal.clave.equals(contrasena)) {
            return false;
        }
        if (temporal.expira.isBefore(LocalDateTime.now())) {
            temporales.remove(normalizado);
            return false;
        }

        Optional<Usuario> usuario = repositorioUsuario.findByCorreoIgnoreCase(normalizado);
        if (usuario.isEmpty()) {
            temporales.remove(normalizado);
            return false;
        }

        Usuario datos = usuario.get();
        // Si la contraseña cambió después de solicitar la temporal, la
        // solicitud queda invalidada para no sobrescribir el cambio.
        if (!datos.getContrasena().equals(temporal.claveAnterior)) {
            temporales.remove(normalizado);
            return false;
        }

        datos.setContrasena(contrasena);
        repositorioUsuario.save(datos);
        temporales.remove(normalizado);
        return true;
    }

    private String generarContrasenaTemporal() {
        StringBuilder sb = new StringBuilder("Inv-");
        for (int i = 0; i < 4; i++) {
            sb.append(LETRAS[AZAR.nextInt(LETRAS.length)]);
        }
        for (int i = 0; i < 3; i++) {
            sb.append(DIGITOS[AZAR.nextInt(DIGITOS.length)]);
        }
        return sb.toString();
    }

    private String urlAcceso() {
        String base = frontendUrl == null ? "" : frontendUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/Index.html";
    }

    private String nombreVisible(Usuario usuario) {
        String nombre = usuario.getNombreEmpresa();
        return (nombre == null || nombre.isBlank()) ? "usuario" : nombre.trim();
    }

    private String textoPlano(Usuario usuario, String clave) {
        return "Hola, " + nombreVisible(usuario) + ":\n\n"
                + "Recibimos una solicitud para recuperar el acceso a tu cuenta de "
                + "InvenPlay asociada al correo " + usuario.getCorreo() + ".\n\n"
                + "Tu contraseña temporal es: " + clave + "\n"
                + "Válida por " + EXPIRACION_MINUTOS + " minutos.\n\n"
                + "Cómo ingresar:\n"
                + "1. Abre InvenPlay y escribe tu correo.\n"
                + "2. Pega la contraseña temporal tal como aparece arriba.\n"
                + "3. Elige tu rol (Empresa, Empleado o Administrador).\n"
                + "4. Al entrar, cámbiala en Configuración > Seguridad.\n\n"
                + "Ingresa en: " + urlAcceso() + "\n\n"
                + "Si no solicitaste este cambio, ignora este correo: tu contraseña "
                + "actual seguirá funcionando y la temporal dejará de ser válida al "
                + "cumplirse el tiempo indicado.\n\n"
                + "Equipo InvenPlay\n";
    }

    private String html(Usuario usuario, String clave) {
        String nombre = HtmlUtils.htmlEscape(nombreVisible(usuario));
        String correo = HtmlUtils.htmlEscape(usuario.getCorreo());
        String url = HtmlUtils.htmlEscape(urlAcceso());
        String claveHtml = HtmlUtils.htmlEscape(clave);

        return """
                <!DOCTYPE html>
                <html lang="es" xmlns="http://www.w3.org/1999/xhtml">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <meta name="x-apple-disable-message-reformatting">
                  <title>Contraseña temporal de InvenPlay</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4eaf0;">
                  <div style="display:none;font-size:1px;color:#f4eaf0;line-height:1px;max-height:0;max-width:0;opacity:0;overflow:hidden;">
                    Tu contraseña temporal de InvenPlay está lista. Válida por {{MINUTOS}} minutos.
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
                                Recibimos una solicitud para recuperar el acceso a tu cuenta de InvenPlay asociada al correo
                                <strong style="color:#4a1942;">{{CORREO}}</strong>.
                              </p>
                              <p style="margin:12px 0 0 0;font-family:'Segoe UI',Arial,sans-serif;font-size:15px;line-height:23px;color:#5a4657;">
                                Generamos una contraseña temporal para que puedas ingresar ahora mismo:
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:22px 36px 0 36px;">
                              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:#fbf6f9;border:1px dashed #d9b6c9;border-radius:14px;">
                                <tr>
                                  <td align="center" style="padding:22px 18px 20px 18px;">
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:11px;line-height:14px;letter-spacing:1.8px;text-transform:uppercase;color:#8a7683;font-weight:600;">Contraseña temporal</div>
                                    <div style="font-family:Consolas,'Courier New',monospace;font-size:31px;line-height:38px;font-weight:700;color:#c70039;letter-spacing:5px;padding-top:10px;">{{CLAVE}}</div>
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:12px;line-height:17px;color:#8a7683;padding-top:8px;">Válida por {{MINUTOS}} minutos</div>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:26px 36px 6px 36px;">
                              <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                                <tr>
                                  <td align="center" bgcolor="#c70039" style="border-radius:10px;background-color:#c70039;">
                                    <a href="{{URL}}" target="_blank" style="display:inline-block;padding:14px 34px;font-family:'Segoe UI',Arial,sans-serif;font-size:15px;line-height:18px;font-weight:700;color:#ffffff;text-decoration:none;border-radius:10px;">Iniciar sesión</a>
                                  </td>
                                </tr>
                              </table>
                              <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:11px;line-height:16px;color:#a08b99;padding-top:10px;">
                                o copia este enlace:
                                <a href="{{URL}}" style="color:#8b1a4a;text-decoration:underline;">{{URL}}</a>
                              </div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:26px 36px 0 36px;">
                              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="background-color:#faf5f7;border-left:4px solid #ffc300;border-radius:0 10px 10px 0;">
                                <tr>
                                  <td style="padding:16px 20px;">
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:13px;line-height:18px;font-weight:700;color:#4a1942;padding-bottom:6px;">Cómo ingresar</div>
                                    <div style="font-family:'Segoe UI',Arial,sans-serif;font-size:13px;line-height:21px;color:#5a4657;">
                                      1. Abre InvenPlay y escribe tu correo.<br>
                                      2. Pega la contraseña temporal tal como aparece arriba.<br>
                                      3. Elige tu rol (Empresa, Empleado o Administrador).<br>
                                      4. Al entrar, cámbiala en <strong>Configuración &rarr; Seguridad</strong>.
                                    </div>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:20px 36px 0 36px;">
                              <p style="margin:0;font-family:'Segoe UI',Arial,sans-serif;font-size:13px;line-height:20px;color:#7a6a76;">
                                <strong style="color:#4a1942;">Importante:</strong> si no solicitaste este cambio, puedes ignorar este correo. Tu contraseña actual seguirá funcionando y la temporal dejará de ser válida al cumplirse el tiempo indicado.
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
                .replace("{{CLAVE}}", claveHtml)
                .replace("{{MINUTOS}}", String.valueOf(EXPIRACION_MINUTOS))
                .replace("{{URL}}", url);
    }

    private static class Temporal {
        private final String clave;
        private final String claveAnterior;
        private final LocalDateTime expira;

        Temporal(String clave, String claveAnterior, LocalDateTime expira) {
            this.clave = clave;
            this.claveAnterior = claveAnterior;
            this.expira = expira;
        }
    }
}
