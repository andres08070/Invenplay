package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.ConfiguracionPagos;
import com.invenplay.demo.BD.ConfiguracionPagosDto;
import com.invenplay.demo.BD.ConfiguracionPagosRequest;
import com.invenplay.demo.Repositorio.RepositorioConfiguracionPagos;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.CifradorSecretos;
import com.invenplay.demo.config.WompiConfiguracion;
import com.invenplay.demo.config.WompiConfiguracion.Ajustes;

import java.time.OffsetDateTime;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resuelve y guarda la configuración de la pasarela.
 *
 * <p>Prioridad: lo guardado en el panel; si un campo está vacío ahí, se usa la
 * variable de entorno correspondiente. Si no hay fila, todo sale del
 * entorno.</p>
 */
@Service
public class ConfiguracionPagosServicio {

    private static final Logger registro =
            LoggerFactory.getLogger(ConfiguracionPagosServicio.class);

    private static final String ORIGEN_PANEL = "PANEL";
    private static final String ORIGEN_ENTORNO = "ENTORNO";
    private static final String ORIGEN_NINGUNO = "NINGUNO";

    private final RepositorioConfiguracionPagos repositorio;
    private final RepositorioUsuario repositorioUsuario;
    private final CifradorSecretos cifrador;
    private final WompiConfiguracion configuracion;

    public ConfiguracionPagosServicio(
            RepositorioConfiguracionPagos repositorio,
            RepositorioUsuario repositorioUsuario,
            CifradorSecretos cifrador,
            WompiConfiguracion configuracion) {

        this.repositorio = repositorio;
        this.repositorioUsuario = repositorioUsuario;
        this.cifrador = cifrador;
        this.configuracion = configuracion;
    }

    /**
     * Al arrancar se publica lo guardado en el panel. Si la tabla todavía no
     * existe o la base no responde, se sigue con las variables de entorno.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void cargarAlIniciar() {
        try {
            configuracion.aplicar(resolver());
        } catch (RuntimeException error) {
            registro.warn("No se pudo leer la configuración de pagos del panel; "
                    + "se usan las variables de entorno: {}", error.getMessage());
            configuracion.volverAlEntorno();
        }
    }

    @Transactional(readOnly = true)
    public ConfiguracionPagosDto obtener() {

        ConfiguracionPagos fila = repositorio
                .findById(ConfiguracionPagos.FILA_UNICA)
                .orElse(null);

        Ajustes ajustes = resolver(fila);

        boolean falloDescifrado = fila != null && falloDescifrado(fila);

        String mensaje = null;

        if (falloDescifrado) {
            mensaje = "No se pudieron leer las llaves guardadas. "
                    + "¿Cambió la contraseña de la base de datos? Vuelve a guardarlas.";
        } else if (!cifrador.disponible()) {
            mensaje = "El cifrado no está disponible: define la contraseña de la "
                    + "base de datos para guardar las llaves protegidas.";
        }

        return new ConfiguracionPagosDto(
                ajustes.ambiente(),
                origen(fila, ajustes),
                ajustes.estaConfigurado(),
                ajustes.puedeValidarEventos(),
                ajustes.puedeConsultarTransacciones(),
                cifrador.disponible(),
                vacio(ajustes.llavePublica()) ? null : ajustes.llavePublica(),
                enmascarar(ajustes.secretoIntegridad()),
                enmascarar(ajustes.secretoEventos()),
                enmascarar(ajustes.llavePrivada()),
                !vacio(ajustes.secretoIntegridad()),
                !vacio(ajustes.secretoEventos()),
                !vacio(ajustes.llavePrivada()),
                vacio(ajustes.urlApi()) ? null : ajustes.urlApi(),
                vacio(ajustes.urlRetorno()) ? null : ajustes.urlRetorno(),
                ajustes.vigenciaMinutos(),
                fila != null && fila.getFechaActualizacion() != null
                        ? fila.getFechaActualizacion().toString()
                        : null,
                fila != null && fila.getActualizadoPor() != null
                        ? fila.getActualizadoPor().getNombreEmpresa()
                        : null,
                mensaje);
    }

    @Transactional
    public ConfiguracionPagosDto guardar(ConfiguracionPagosRequest solicitud,
                                         Integer idAdmin) {

        if (solicitud == null) {
            throw new IllegalArgumentException("Faltan los datos de configuración");
        }

        String ambiente = normalizarAmbiente(solicitud.ambiente());

        String urlRetorno = limpiar(solicitud.urlRetorno());

        if (urlRetorno != null) {
            if (urlRetorno.length() > 255) {
                throw new IllegalArgumentException(
                        "La URL de retorno no puede superar 255 caracteres");
            }
            if (!urlRetorno.startsWith("http://") && !urlRetorno.startsWith("https://")) {
                throw new IllegalArgumentException(
                        "La URL de retorno debe empezar por http:// o https://");
            }
        }

        boolean produccion = WompiConfiguracion.AMBIENTE_PRODUCCION.equals(ambiente);

        validarPrefijo(solicitud.llavePublica(),
                produccion ? "pub_prod_" : "pub_test_", "La llave pública", ambiente);
        validarPrefijo(solicitud.secretoIntegridad(),
                produccion ? "prod_integrity_" : "test_integrity_",
                "El secreto de integridad", ambiente);
        validarPrefijo(solicitud.secretoEventos(),
                produccion ? "prod_events_" : "test_events_",
                "El secreto de eventos", ambiente);
        validarPrefijo(solicitud.llavePrivada(),
                produccion ? "prv_prod_" : "prv_test_", "La llave privada", ambiente);

        int vigencia = solicitud.vigenciaMinutos() != null
                ? solicitud.vigenciaMinutos()
                : 30;

        if (vigencia < 5 || vigencia > 240) {
            throw new IllegalArgumentException(
                    "La vigencia del checkout debe estar entre 5 y 240 minutos");
        }

        ConfiguracionPagos fila = repositorio
                .findById(ConfiguracionPagos.FILA_UNICA)
                .orElseGet(() -> {
                    ConfiguracionPagos nueva = new ConfiguracionPagos();
                    nueva.setIdConfiguracion(ConfiguracionPagos.FILA_UNICA);
                    return nueva;
                });

        fila.setAmbiente(ambiente);

        // Un campo en blanco significa "no cambiar": el administrador puede
        // ajustar el ambiente o la URL sin reescribir los secretos.
        if (limpiar(solicitud.llavePublica()) != null) {
            fila.setLlavePublica(cifrador.cifrar(limpiar(solicitud.llavePublica())));
        }

        if (limpiar(solicitud.secretoIntegridad()) != null) {
            fila.setSecretoIntegridad(cifrador.cifrar(limpiar(solicitud.secretoIntegridad())));
        }

        if (limpiar(solicitud.secretoEventos()) != null) {
            fila.setSecretoEventos(cifrador.cifrar(limpiar(solicitud.secretoEventos())));
        }

        if (limpiar(solicitud.llavePrivada()) != null) {
            fila.setLlavePrivada(cifrador.cifrar(limpiar(solicitud.llavePrivada())));
        }

        if (urlRetorno != null) {
            fila.setUrlRetorno(urlRetorno);
        }

        fila.setVigenciaMinutos(vigencia);
        fila.setFechaActualizacion(OffsetDateTime.now());

        if (idAdmin != null) {
            repositorioUsuario.findById(idAdmin).ifPresent(fila::setActualizadoPor);
        }

        repositorio.save(fila);

        Ajustes resueltos = resolver(fila);

        // Si cambió el ambiente pero quedaron llaves del otro, el checkout
        // cobraría con una llave que no corresponde: se rechaza antes de
        // publicar el cambio.
        validarCoherencia(resueltos, ambiente);

        configuracion.aplicar(resueltos);

        registro.info("Configuración de pagos actualizada por el administrador {} "
                + "(ambiente {})", idAdmin, ambiente);

        return obtener();
    }

    /** Borra lo del panel y vuelve a las variables de entorno. */
    @Transactional
    public ConfiguracionPagosDto restablecer() {
        repositorio.findById(ConfiguracionPagos.FILA_UNICA)
                .ifPresent(repositorio::delete);

        configuracion.volverAlEntorno();

        return obtener();
    }

    /* =========================================================
       Resolución
       ========================================================= */

    private Ajustes resolver() {
        return resolver(repositorio
                .findById(ConfiguracionPagos.FILA_UNICA)
                .orElse(null));
    }

    private Ajustes resolver(ConfiguracionPagos fila) {

        Ajustes entorno = configuracion.entorno();

        if (fila == null) {
            return entorno;
        }

        String ambiente = normalizarAmbiente(fila.getAmbiente());

        String urlApi = WompiConfiguracion.AMBIENTE_PRODUCCION.equals(ambiente)
                ? WompiConfiguracion.URL_API_PRODUCCION
                : WompiConfiguracion.URL_API_PRUEBAS;

        int vigencia = fila.getVigenciaMinutos() >= 5
                && fila.getVigenciaMinutos() <= 240
                        ? fila.getVigenciaMinutos()
                        : entorno.vigenciaMinutos();

        return new Ajustes(
                primero(leer(fila.getLlavePublica()), entorno.llavePublica()),
                primero(leer(fila.getSecretoIntegridad()), entorno.secretoIntegridad()),
                primero(leer(fila.getSecretoEventos()), entorno.secretoEventos()),
                primero(leer(fila.getLlavePrivada()), entorno.llavePrivada()),
                vacio(entorno.urlCheckout())
                        ? WompiConfiguracion.URL_CHECKOUT
                        : entorno.urlCheckout(),
                urlApi,
                primero(limpiar(fila.getUrlRetorno()), entorno.urlRetorno()),
                vigencia,
                ambiente,
                true);
    }

    private String leer(String almacenado) {
        if (vacio(almacenado)) {
            return null;
        }
        return cifrador.descifrar(almacenado);
    }

    private boolean falloDescifrado(ConfiguracionPagos fila) {
        return ilegible(fila.getLlavePublica())
                || ilegible(fila.getSecretoIntegridad())
                || ilegible(fila.getSecretoEventos())
                || ilegible(fila.getLlavePrivada());
    }

    private boolean ilegible(String almacenado) {
        return CifradorSecretos.estaCifrado(almacenado)
                && cifrador.descifrar(almacenado) == null;
    }

    /* =========================================================
       Utilidades
       ========================================================= */

    private String origen(ConfiguracionPagos fila, Ajustes ajustes) {
        if (fila != null) {
            return ORIGEN_PANEL;
        }
        return ajustes.estaConfigurado() ? ORIGEN_ENTORNO : ORIGEN_NINGUNO;
    }

    private static String normalizarAmbiente(String valor) {

        String limpio = valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);

        if (limpio.isEmpty()) {
            return WompiConfiguracion.AMBIENTE_PRUEBAS;
        }

        if (!WompiConfiguracion.AMBIENTE_PRUEBAS.equals(limpio)
                && !WompiConfiguracion.AMBIENTE_PRODUCCION.equals(limpio)) {
            throw new IllegalArgumentException(
                    "El ambiente debe ser PRUEBAS o PRODUCCION");
        }

        return limpio;
    }

    private static void validarPrefijo(String valor, String prefijo, String nombre,
                                       String ambiente) {

        String limpio = limpiar(valor);

        if (limpio == null || limpio.startsWith(prefijo)) {
            return;
        }

        boolean esDeProduccion = limpio.startsWith("pub_prod_")
                || limpio.startsWith("prv_prod_")
                || limpio.startsWith("prod_integrity_")
                || limpio.startsWith("prod_events_");

        boolean esDePruebas = limpio.startsWith("pub_test_")
                || limpio.startsWith("prv_test_")
                || limpio.startsWith("test_integrity_")
                || limpio.startsWith("test_events_");

        boolean produccion = WompiConfiguracion.AMBIENTE_PRODUCCION.equals(ambiente);

        String detalle;

        if (esDeProduccion && !produccion) {
            detalle = "Esa llave es de producción, pero el ambiente seleccionado "
                    + "es Pruebas. Cambia el ambiente a Producción y vuelve a guardar.";
        } else if (esDePruebas && produccion) {
            detalle = "Esa llave es de pruebas, pero el ambiente seleccionado "
                    + "es Producción. Cambia el ambiente a Pruebas o usa las "
                    + "llaves de producción.";
        } else {
            detalle = "Debe empezar por \"" + prefijo
                    + "\" para el ambiente seleccionado.";
        }

        throw new IllegalArgumentException(nombre + ": " + detalle);
    }

    /**
     * Revisa el juego completo de valores (lo del panel más lo que venga del
     * entorno) contra el ambiente elegido.
     */
    private static void validarCoherencia(Ajustes ajustes, String ambiente) {

        boolean produccion = WompiConfiguracion.AMBIENTE_PRODUCCION.equals(ambiente);

        validarPrefijo(ajustes.llavePublica(),
                produccion ? "pub_prod_" : "pub_test_",
                "La llave pública en uso", ambiente);
        validarPrefijo(ajustes.secretoIntegridad(),
                produccion ? "prod_integrity_" : "test_integrity_",
                "El secreto de integridad en uso", ambiente);
        validarPrefijo(ajustes.secretoEventos(),
                produccion ? "prod_events_" : "test_events_",
                "El secreto de eventos en uso", ambiente);
        validarPrefijo(ajustes.llavePrivada(),
                produccion ? "prv_prod_" : "prv_test_",
                "La llave privada en uso", ambiente);
    }

    private static String primero(String candidato, String respaldo) {
        return candidato != null && !candidato.isBlank() ? candidato : respaldo;
    }

    private static String limpiar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    private static boolean vacio(String valor) {
        return valor == null || valor.isBlank();
    }

    /**
     * Muestra solo el inicio y los últimos cuatro caracteres: sirve para que
     * el administrador reconozca la llave sin exponerla.
     */
    private static String enmascarar(String valor) {

        if (vacio(valor)) {
            return null;
        }

        String limpio = valor.trim();

        if (limpio.length() <= 10) {
            return "••••••";
        }

        int inicio = Math.min(9, limpio.length() - 4);

        return limpio.substring(0, inicio)
                + "…"
                + limpio.substring(limpio.length() - 4);
    }
}
