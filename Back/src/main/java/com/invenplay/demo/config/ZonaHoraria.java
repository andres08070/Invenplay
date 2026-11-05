package com.invenplay.demo.config;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Zona horaria del negocio.
 *
 * <p>Todos los cortes de día (ventas de hoy, serie diaria, reportes,
 * resumen de inventario) se calculan en esta zona y no en la del servidor.
 * Así el día cambia a las <b>00:00 de Colombia</b> aunque el servidor esté
 * configurado en UTC u otra zona.</p>
 *
 * <p>Se puede cambiar con la variable de entorno {@code APP_ZONA_HORARIA}
 * o la propiedad {@code app.zona-horaria}. Si el valor no es una zona IANA
 * válida se usa {@value #ZONA_POR_DEFECTO} y se registra el aviso.</p>
 */
@Component
public class ZonaHoraria {

    /** Zona por defecto del negocio. */
    public static final String ZONA_POR_DEFECTO = "America/Bogota";

    private static final Logger registro = LoggerFactory.getLogger(ZonaHoraria.class);

    private final ZoneId zona;

    public ZonaHoraria(
            @Value("${app.zona-horaria:" + ZONA_POR_DEFECTO + "}") String nombre) {
        this.zona = resolver(nombre);
    }

    private static ZoneId resolver(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return ZoneId.of(ZONA_POR_DEFECTO);
        }

        try {
            return ZoneId.of(nombre.trim());
        } catch (DateTimeException error) {
            registro.warn("La zona horaria '{}' no es válida; se usa {}",
                    nombre, ZONA_POR_DEFECTO);
            return ZoneId.of(ZONA_POR_DEFECTO);
        }
    }

    /** Zona del negocio. */
    public ZoneId zona() {
        return zona;
    }

    /** Fecha de hoy en la zona del negocio. */
    public LocalDate hoy() {
        return LocalDate.now(zona);
    }

    /** Instante en que empieza el día indicado (00:00 en la zona del negocio). */
    public OffsetDateTime inicioDelDia(LocalDate dia) {
        return dia.atStartOfDay(zona).toOffsetDateTime();
    }

    /** Instante en que empieza hoy (00:00 en la zona del negocio). */
    public OffsetDateTime inicioDelDia() {
        return inicioDelDia(hoy());
    }

    /** Instante en que empieza el día siguiente (00:00 del día siguiente). */
    public OffsetDateTime inicioDelDiaSiguiente() {
        return inicioDelDia(hoy().plusDays(1));
    }
}
