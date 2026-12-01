package com.invenplay.demo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Llaves y direcciones de Wompi que usa la aplicación en este momento.
 *
 * <p>Hay dos orígenes: las variables de entorno ({@code WOMPI_*}) y lo que el
 * administrador guarda desde el panel (tabla {@code configuracion_pagos}).
 * {@code ConfiguracionPagosServicio} resuelve cuál manda y llama a
 * {@link #aplicar(Ajustes)}; así un cambio en el panel surte efecto sin
 * reiniciar.</p>
 *
 * <p>Las llaves de prueba empiezan con {@code pub_test_} / {@code prv_test_};
 * las de producción, con {@code pub_prod_} / {@code prv_prod_}.</p>
 */
@Component
public class WompiConfiguracion {

    public static final String AMBIENTE_PRUEBAS = "PRUEBAS";
    public static final String AMBIENTE_PRODUCCION = "PRODUCCION";

    public static final String URL_API_PRUEBAS = "https://sandbox.wompi.co/v1";
    public static final String URL_API_PRODUCCION = "https://production.wompi.co/v1";
    public static final String URL_CHECKOUT = "https://checkout.wompi.co/p/";

    private static final String MARCA_SIN_CONFIGURAR = "CAMBIA";

    /**
     * Juego de valores resuelto. {@code desdePanel} indica que viene de la
     * base y no de las variables de entorno.
     */
    public record Ajustes(
            String llavePublica,
            String secretoIntegridad,
            String secretoEventos,
            String llavePrivada,
            String urlCheckout,
            String urlApi,
            String urlRetorno,
            int vigenciaMinutos,
            String ambiente,
            boolean desdePanel
    ) {

        public boolean estaConfigurado() {
            return pareceConfigurada(llavePublica)
                    && pareceConfigurada(secretoIntegridad)
                    && urlCheckout != null
                    && !urlCheckout.isBlank();
        }

        public boolean puedeConsultarTransacciones() {
            return estaConfigurado()
                    && pareceConfigurada(llavePrivada)
                    && urlApi != null
                    && !urlApi.isBlank();
        }

        public boolean puedeValidarEventos() {
            return pareceConfigurada(secretoEventos);
        }
    }

    private final Ajustes entorno;

    /** Valores vigentes. Se reemplaza completo para no leer estados a medias. */
    private volatile Ajustes actual;

    public WompiConfiguracion(
            @Value("${app.pagos.wompi.llave-publica:pub_test_CAMBIA_ESTA_LLAVE}")
            String llavePublica,
            @Value("${app.pagos.wompi.secreto-integridad:test_integrity_CAMBIA_ESTE_SECRETO}")
            String secretoIntegridad,
            @Value("${app.pagos.wompi.secreto-eventos:test_events_CAMBIA_ESTE_SECRETO}")
            String secretoEventos,
            @Value("${app.pagos.wompi.llave-privada:}") String llavePrivada,
            @Value("${app.pagos.wompi.url-checkout:" + URL_CHECKOUT + "}")
            String urlCheckout,
            @Value("${app.pagos.wompi.url-api:" + URL_API_PRUEBAS + "}")
            String urlApi,
            @Value("${app.pagos.url-retorno:http://localhost:8080/empresa}")
            String urlRetorno,
            @Value("${app.pagos.vigencia-minutos:30}") int vigenciaMinutos) {

        this.entorno = new Ajustes(
                limpiar(llavePublica),
                limpiar(secretoIntegridad),
                limpiar(secretoEventos),
                limpiar(llavePrivada),
                limpiar(urlCheckout),
                limpiar(urlApi),
                limpiar(urlRetorno),
                normalizarVigencia(vigenciaMinutos),
                inferirAmbiente(limpiar(urlApi)),
                false);

        this.actual = this.entorno;
    }

    private static String limpiar(String valor) {
        return valor == null ? "" : valor.trim();
    }

    private static int normalizarVigencia(int minutos) {
        return Math.max(5, Math.min(minutos, 240));
    }

    private static String inferirAmbiente(String urlApi) {
        return urlApi != null && urlApi.contains("production")
                ? AMBIENTE_PRODUCCION
                : AMBIENTE_PRUEBAS;
    }

    private static boolean pareceConfigurada(String valor) {
        return valor != null
                && !valor.isBlank()
                && !valor.contains(MARCA_SIN_CONFIGURAR);
    }

    /** Publica los valores resueltos (por ejemplo, después de guardar el panel). */
    public void aplicar(Ajustes nuevos) {
        this.actual = nuevos != null ? nuevos : entorno;
    }

    /** Vuelve a las variables de entorno. */
    public void volverAlEntorno() {
        this.actual = entorno;
    }

    /** Valores vigentes. */
    public Ajustes actual() {
        return actual;
    }

    /** Valores de las variables de entorno (sin lo del panel). */
    public Ajustes entorno() {
        return entorno;
    }

    public boolean estaConfigurado() {
        return actual.estaConfigurado();
    }

    public boolean puedeConsultarTransacciones() {
        return actual.puedeConsultarTransacciones();
    }

    public boolean puedeValidarEventos() {
        return actual.puedeValidarEventos();
    }

    public String getLlavePublica() {
        return actual.llavePublica();
    }

    public String getSecretoIntegridad() {
        return actual.secretoIntegridad();
    }

    public String getSecretoEventos() {
        return actual.secretoEventos();
    }

    public String getLlavePrivada() {
        return actual.llavePrivada();
    }

    public String getUrlCheckout() {
        return actual.urlCheckout();
    }

    public String getUrlApi() {
        return actual.urlApi();
    }

    public String getUrlRetorno() {
        return actual.urlRetorno();
    }

    public int getVigenciaMinutos() {
        return actual.vigenciaMinutos();
    }
}
