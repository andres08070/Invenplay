package com.invenplay.demo.Servicio;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Revisa cada minuto las empresas y desactiva los locales que quedaron sin
 * licencia vigente. Así el local no sigue operando después de que se vence la
 * compra, aunque nadie abra el panel.
 */
@Component
public class SincronizacionLocalesServicio {

    private static final Logger registro =
            LoggerFactory.getLogger(SincronizacionLocalesServicio.class);

    private final EmpresaEquipoServicio equipoServicio;

    public SincronizacionLocalesServicio(EmpresaEquipoServicio equipoServicio) {
        this.equipoServicio = equipoServicio;
    }

    @PostConstruct
    void avisar() {
        registro.info("Revisión de licencias de locales activa (cada 30 segundos)");
    }

    @Scheduled(
            initialDelayString = "${app.locales.sincronizacion-inicial-ms:15000}",
            fixedDelayString = "${app.locales.sincronizacion-ms:30000}")
    public void revisarLicencias() {
        try {
            equipoServicio.sincronizarTodas();
        } catch (RuntimeException error) {
            registro.error("No se pudieron revisar las licencias de locales", error);
        }
    }
}
