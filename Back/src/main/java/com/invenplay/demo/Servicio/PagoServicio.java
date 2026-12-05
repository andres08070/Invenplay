package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.EstadoPagoDto;
import com.invenplay.demo.BD.OrdenPagoDto;
import com.invenplay.demo.BD.PagoDto;
import com.invenplay.demo.BD.PagoSuscripcion;
import com.invenplay.demo.BD.PagosAdminDto;
import com.invenplay.demo.BD.LicenciaLocal;
import com.invenplay.demo.BD.PlanDto;
import com.invenplay.demo.BD.PlanLocal;
import com.invenplay.demo.BD.PlanLocalDto;
import com.invenplay.demo.BD.PlanLocalRequest;
import com.invenplay.demo.BD.PlanRequest;
import com.invenplay.demo.BD.PlanSuscripcion;
import com.invenplay.demo.BD.ResumenPagosDto;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.Repositorio.RepositorioLicenciaLocal;
import com.invenplay.demo.Repositorio.RepositorioPagoSuscripcion;
import com.invenplay.demo.Repositorio.RepositorioPlanLocal;
import com.invenplay.demo.Repositorio.RepositorioPlanSuscripcion;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.config.WompiConfiguracion;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Planes y pagos de suscripción.
 *
 * <p>Reglas que se sostienen en el servidor y no en el navegador:</p>
 * <ul>
 *   <li>El cliente solo elige un plan; los días y el valor salen de la base
 *       de datos.</li>
 *   <li>La referencia es única y el pago se aplica una sola vez: los
 *       reintentos de Wompi no suman días de más.</li>
 *   <li>Los días se suman a partir de la fecha de fin si todavía está
 *       vigente; si ya venció, se parte de hoy, igual que el ajuste manual
 *       del administrador.</li>
 * </ul>
 */
@Service
public class PagoServicio {

    private static final Logger registro = LoggerFactory.getLogger(PagoServicio.class);

    private static final int MIN_DIAS = 1;
    private static final int MAX_DIAS = 3650;
    private static final int MAX_DETALLE = 4000;
    private static final BigDecimal MAX_VALOR = new BigDecimal("999999999");

    private final RepositorioPlanSuscripcion repositorioPlan;
    private final RepositorioPlanLocal repositorioPlanLocal;
    private final RepositorioLicenciaLocal repositorioLicencia;
    private final RepositorioPagoSuscripcion repositorioPago;
    private final RepositorioUsuario repositorioUsuario;
    private final WompiServicio wompi;
    private final WompiConfiguracion configuracion;

    private final SecureRandom aleatorio = new SecureRandom();

    public PagoServicio(RepositorioPlanSuscripcion repositorioPlan,
                        RepositorioPlanLocal repositorioPlanLocal,
                        RepositorioLicenciaLocal repositorioLicencia,
                        RepositorioPagoSuscripcion repositorioPago,
                        RepositorioUsuario repositorioUsuario,
                        WompiServicio wompi,
                        WompiConfiguracion configuracion) {
        this.repositorioPlan = repositorioPlan;
        this.repositorioPlanLocal = repositorioPlanLocal;
        this.repositorioLicencia = repositorioLicencia;
        this.repositorioPago = repositorioPago;
        this.repositorioUsuario = repositorioUsuario;
        this.wompi = wompi;
        this.configuracion = configuracion;
    }

    /* =========================================================
       Panel de la empresa
       ========================================================= */

    /** Indica si el checkout está configurado (llaves cargadas). */
    public boolean pagosHabilitados() {
        return configuracion.estaConfigurado();
    }

    @Transactional(readOnly = true)
    public List<PlanDto> planesDisponibles() {
        return repositorioPlan.findByActivoTrueOrderByOrdenAscDiasAsc()
                .stream()
                .map(PlanDto::de)
                .toList();
    }

    /** Paquetes de locales adicionales que ofrece el panel. */
    @Transactional(readOnly = true)
    public List<PlanLocalDto> planesLocalesDisponibles() {
        return repositorioPlanLocal.findByActivoTrueOrderByOrdenAscLocalesAsc()
                .stream()
                .map(PlanLocalDto::de)
                .toList();
    }

    /** Compra de días de membresía. */
    @Transactional
    public OrdenPagoDto crearOrden(Integer idEmpresa, Integer idPlan) {
        return crearOrden(idEmpresa, idPlan, PagoSuscripcion.TIPO_SUSCRIPCION);
    }

    /**
     * Crea la orden y devuelve la URL firmada de Wompi. El precio y las
     * unidades (días o locales) se toman de la base, nunca del navegador.
     */
    @Transactional
    public OrdenPagoDto crearOrden(Integer idEmpresa, Integer idPlan, String tipoSolicitado) {

        boolean locales = PagoSuscripcion.TIPO_LOCALES.equalsIgnoreCase(tipoSolicitado);

        if (!configuracion.estaConfigurado()) {
            throw new IllegalStateException(
                    "Los pagos en línea todavía no están habilitados. "
                    + "Escríbenos por WhatsApp para renovar tu suscripción.");
        }

        if (idPlan == null) {
            throw new IllegalArgumentException(locales
                    ? "Elige un paquete de locales"
                    : "Elige un plan de suscripción");
        }

        Usuario empresa = repositorioUsuario.findConRelaciones(idEmpresa)
                .orElseThrow(() -> new NoSuchElementException("La empresa no existe"));

        if (empresa.getEstado() == null
                || !"Activo".equalsIgnoreCase(empresa.getEstado().getNombre())) {
            throw new IllegalStateException(
                    "La cuenta está inactiva. Contacta al administrador.");
        }

        PagoSuscripcion pago = new PagoSuscripcion();
        pago.setEmpresa(empresa);
        pago.setCorreo(empresa.getCorreo());
        pago.setReferencia(generarReferencia(idEmpresa));
        pago.setProveedor("WOMPI");
        pago.setEstado(PagoSuscripcion.ESTADO_PENDIENTE);
        pago.setMoneda("COP");

        BigDecimal valor;
        BigDecimal iva;

        if (locales) {

            PlanLocal planLocal = repositorioPlanLocal.findById(idPlan)
                    .orElseThrow(() -> new NoSuchElementException("El paquete no existe"));

            if (!planLocal.isActivo()) {
                throw new IllegalArgumentException("Ese paquete ya no está disponible");
            }

            valor = planLocal.getPrecio();
            iva = BigDecimal.ZERO;

            pago.setTipo(PagoSuscripcion.TIPO_LOCALES);
            pago.setPlanLocal(planLocal);
            pago.setDias(planLocal.getDias());
            pago.setLocales(planLocal.getLocales());
            pago.setIvaPorcentaje(BigDecimal.ZERO);

        } else {

            PlanSuscripcion plan = repositorioPlan.findById(idPlan)
                    .orElseThrow(() -> new NoSuchElementException("El plan no existe"));

            if (!plan.isActivo()) {
                throw new IllegalArgumentException("Ese plan ya no está disponible");
            }

            valor = plan.getPrecio();
            iva = plan.getIvaPorcentaje();

            pago.setTipo(PagoSuscripcion.TIPO_SUSCRIPCION);
            pago.setPlan(plan);
            pago.setDias(plan.getDias());
            pago.setLocales(0);
            pago.setIvaPorcentaje(plan.getIvaPorcentaje());
        }

        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException(
                    "El plan no tiene un precio válido. Contacta al administrador.");
        }

        pago.setValor(valor.setScale(2, RoundingMode.HALF_UP));

        repositorioPago.save(pago);

        long montoCentavos = pago.getValor().movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();

        String expiracion = wompi.expiracion();

        String url = wompi.urlCheckout(
                pago.getReferencia(),
                montoCentavos,
                expiracion,
                empresa.getCorreo(),
                ivaEnCentavos(valor, iva));

        registro.info("Orden de pago {} creada para la empresa {} ({}: {}, {} COP)",
                pago.getReferencia(), idEmpresa,
                locales ? "locales" : "días",
                locales ? pago.getLocales() : pago.getDias(),
                valor);

        return new OrdenPagoDto(
                pago.getReferencia(),
                pago.getValor(),
                montoCentavos,
                "COP",
                url,
                expiracion,
                configuracion.getLlavePublica());
    }

    /**
     * Estado de una orden. Si sigue pendiente y el navegador trae el id de la
     * transacción, se concilia contra la API de Wompi: así el pago se aplica
     * aunque el evento no haya llegado todavía.
     */
    @Transactional
    public EstadoPagoDto estado(Integer idEmpresa, String referencia,
                                String idTransaccion) {

        if (referencia == null || referencia.isBlank()) {
            throw new IllegalArgumentException("Falta la referencia del pago");
        }

        PagoSuscripcion pago = repositorioPago
                .findByReferenciaParaActualizar(referencia.trim())
                .orElseThrow(() -> new NoSuchElementException(
                        "No encontramos ese pago"));

        if (pago.getEmpresa() == null
                || !pago.getEmpresa().getIdUsuario().equals(idEmpresa)) {
            throw new NoSuchElementException("No encontramos ese pago");
        }

        if (pago.estaAprobado()) {
            return construirEstado(pago, "Pago aprobado. Los días ya se sumaron.");
        }

        if (PagoSuscripcion.ESTADO_PENDIENTE.equals(pago.getEstado())
                && idTransaccion != null
                && !idTransaccion.isBlank()
                && configuracion.puedeConsultarTransacciones()) {

            try {
                JsonNode transaccion = wompi.consultarTransaccion(idTransaccion);
                aplicarTransaccion(pago, transaccion);
            } catch (RuntimeException error) {
                // La conciliación es un extra: si falla, el pago sigue
                // pendiente y el evento de Wompi lo resolverá.
                registro.warn("No se pudo conciliar la orden {}: {}",
                        referencia, error.getMessage());
            }
        }

        return construirEstado(pago, mensajeDe(pago));
    }

    @Transactional(readOnly = true)
    public List<PagoDto> historial(Integer idEmpresa) {
        return repositorioPago
                .findTop20ByEmpresa_IdUsuarioOrderByFechaCreacionDesc(idEmpresa)
                .stream()
                .map(pago -> PagoDto.de(pago, nombreEmpresa(pago)))
                .toList();
    }

    /* =========================================================
       Webhook de Wompi
       ========================================================= */

    /**
     * Aplica un evento {@code transaction.updated}. La firma se valida antes
     * de llamar aquí; si la transacción no corresponde a ninguna orden, el
     * evento se ignora.
     */
    @Transactional
    public void procesarEvento(JsonNode evento) {

        JsonNode transaccion = evento.path("data").path("transaction");

        if (transaccion.isMissingNode() || transaccion.isNull()) {
            registro.warn("Evento de Wompi sin transacción: se ignora");
            return;
        }

        String referencia = transaccion.path("reference").asText("");

        if (referencia.isBlank()) {
            registro.warn("Evento de Wompi sin referencia: se ignora");
            return;
        }

        PagoSuscripcion pago = repositorioPago
                .findByReferenciaParaActualizar(referencia)
                .orElse(null);

        if (pago == null) {
            registro.warn("Evento de Wompi para una referencia desconocida: {}",
                    referencia);
            return;
        }

        aplicarTransaccion(pago, transaccion);
    }

    /**
     * Marca el pago y suma los días. Es idempotente: si la orden ya está
     * aprobada no vuelve a tocar la suscripción.
     */
    private void aplicarTransaccion(PagoSuscripcion pago, JsonNode transaccion) {

        String estadoWompi = transaccion.path("status").asText("");
        String idTransaccion = transaccion.path("id").asText("");
        String referenciaWompi = transaccion.path("reference").asText("");

        if (!referenciaWompi.isBlank()
                && !referenciaWompi.equals(pago.getReferencia())) {
            registro.error("La transacción {} no corresponde a la orden {}",
                    idTransaccion, pago.getReferencia());
            return;
        }

        if (pago.estaAprobado()) {
            // Reintento del webhook o conciliación posterior: nada que hacer.
            return;
        }

        OffsetDateTime ahora = OffsetDateTime.now();

        pago.setIdTransaccion(idTransaccion.isBlank() ? null : idTransaccion);
        pago.setMetodoPago(textoONulo(
                transaccion.path("payment_method_type").asText("")));
        pago.setFechaActualizacion(ahora);
        pago.setDetalle(recortar(transaccion.toString()));

        switch (estadoWompi) {

            case "APPROVED" -> {

                long montoCentavos = transaccion.path("amount_in_cents").asLong(-1);
                long esperado = pago.getValor().movePointRight(2)
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact();

                if (montoCentavos != esperado) {
                    registro.error("Monto inesperado en la orden {}: llegaron {} "
                            + "centavos y se esperaban {}",
                            pago.getReferencia(), montoCentavos, esperado);
                    pago.setEstado(PagoSuscripcion.ESTADO_ERROR);
                    repositorioPago.save(pago);
                    return;
                }

                if (PagoSuscripcion.TIPO_LOCALES.equals(pago.getTipo())) {
                    aplicarLocales(pago);
                } else {
                    aplicarDias(pago, ahora);
                }

                pago.setEstado(PagoSuscripcion.ESTADO_APROBADO);
                pago.setFechaPago(ahora);

                registro.info("Pago {} aprobado: {} días / {} locales para la empresa {}",
                        pago.getReferencia(), pago.getDias(), pago.getLocales(),
                        pago.getEmpresa().getIdUsuario());
            }

            case "DECLINED" -> pago.setEstado(PagoSuscripcion.ESTADO_RECHAZADO);
            case "VOIDED" -> pago.setEstado(PagoSuscripcion.ESTADO_ANULADO);
            case "ERROR" -> pago.setEstado(PagoSuscripcion.ESTADO_ERROR);

            default -> {
                // PENDING u otro estado intermedio: se deja como está.
                repositorioPago.save(pago);
                return;
            }
        }

        repositorioPago.save(pago);
    }

    /**
     * Suma los días del pago a la suscripción de la empresa. Si no había
     * fecha o ya venció, la base es el momento del pago.
     */
    private void aplicarDias(PagoSuscripcion pago, OffsetDateTime ahora) {
        Usuario empresa = pago.getEmpresa();
        OffsetDateTime anterior = empresa.getFechaFinSuscripcion();

        OffsetDateTime base = anterior;

        if (base == null || base.isBefore(ahora)) {
            base = ahora;
        }

        OffsetDateTime nueva = base.plusDays(pago.getDias());

        empresa.setFechaFinSuscripcion(nueva);
        repositorioUsuario.save(empresa);

        pago.setFechaFinAnterior(anterior);
        pago.setFechaFinNueva(nueva);
    }

    /**
     * Crea la licencia de locales del pago. Cada compra dura los días del
     * paquete (30 por defecto), así que se renueva comprando de nuevo.
     */
    private void aplicarLocales(PagoSuscripcion pago) {

        int dias = pago.getDias() != null && pago.getDias() > 0
                ? pago.getDias()
                : 30;

        OffsetDateTime ahora = OffsetDateTime.now();

        LicenciaLocal licencia = new LicenciaLocal();
        licencia.setEmpresa(pago.getEmpresa());
        licencia.setLocales(pago.getLocales());
        licencia.setFechaInicio(ahora);
        licencia.setFechaFin(ahora.plusDays(dias));
        licencia.setPago(pago);

        repositorioLicencia.save(licencia);

        registro.info("Licencia de {} local(es) por {} días para la empresa {}",
                pago.getLocales(), dias, pago.getEmpresa().getIdUsuario());
    }

    /* =========================================================
       Administración de planes
       ========================================================= */

    @Transactional(readOnly = true)
    public List<PlanDto> listarPlanes() {
        return repositorioPlan.findAllByOrderByOrdenAscDiasAsc()
                .stream()
                .map(PlanDto::de)
                .toList();
    }

    @Transactional
    public PlanDto crearPlan(PlanRequest solicitud) {
        PlanSuscripcion plan = new PlanSuscripcion();
        aplicarSolicitud(plan, solicitud, null);
        return PlanDto.de(repositorioPlan.save(plan));
    }

    @Transactional
    public PlanDto actualizarPlan(Integer idPlan, PlanRequest solicitud) {
        PlanSuscripcion plan = repositorioPlan.findById(idPlan)
                .orElseThrow(() -> new NoSuchElementException("El plan no existe"));

        aplicarSolicitud(plan, solicitud, idPlan);
        return PlanDto.de(repositorioPlan.save(plan));
    }

    @Transactional
    public void eliminarPlan(Integer idPlan) {
        PlanSuscripcion plan = repositorioPlan.findById(idPlan)
                .orElseThrow(() -> new NoSuchElementException("El plan no existe"));

        // Los pagos históricos conservan sus días y su valor; el vínculo con
        // el plan queda en nulo (ON DELETE SET NULL).
        repositorioPlan.delete(plan);
    }

    /* ---------------------------------------------------------
       Paquetes de locales adicionales
       --------------------------------------------------------- */

    @Transactional(readOnly = true)
    public List<PlanLocalDto> listarPlanesLocal() {
        return repositorioPlanLocal.findAllByOrderByOrdenAscLocalesAsc()
                .stream()
                .map(PlanLocalDto::de)
                .toList();
    }

    @Transactional
    public PlanLocalDto crearPlanLocal(PlanLocalRequest solicitud) {
        PlanLocal plan = new PlanLocal();
        aplicarSolicitudLocal(plan, solicitud, null);
        return PlanLocalDto.de(repositorioPlanLocal.save(plan));
    }

    @Transactional
    public PlanLocalDto actualizarPlanLocal(Integer idPlanLocal,
                                            PlanLocalRequest solicitud) {

        PlanLocal plan = repositorioPlanLocal.findById(idPlanLocal)
                .orElseThrow(() -> new NoSuchElementException("El paquete no existe"));

        aplicarSolicitudLocal(plan, solicitud, idPlanLocal);
        return PlanLocalDto.de(repositorioPlanLocal.save(plan));
    }

    @Transactional
    public void eliminarPlanLocal(Integer idPlanLocal) {
        PlanLocal plan = repositorioPlanLocal.findById(idPlanLocal)
                .orElseThrow(() -> new NoSuchElementException("El paquete no existe"));

        repositorioPlanLocal.delete(plan);
    }

    @Transactional(readOnly = true)
    public List<PagoDto> listarPagos() {
        return repositorioPago.findTop100ByOrderByFechaCreacionDesc()
                .stream()
                .map(pago -> PagoDto.de(pago, nombreEmpresa(pago)))
                .toList();
    }

    /**
     * Pagos filtrados por estado, empresa (texto libre) y periodo.
     *
     * @param estado PENDIENTE, APROBADO, RECHAZADO, ANULADO, ERROR o nulo.
     * @param texto  busca en nombre de empresa, correo, NIT y referencia.
     * @param dias   últimos N días; nulo o 0 = todo el histórico.
     */
    @Transactional(readOnly = true)
    public PagosAdminDto buscarPagos(String estado, String texto, Integer dias) {

        String estadoFiltro = normalizarEstado(estado);

        OffsetDateTime desde;

        if (dias != null && dias > 0) {
            desde = OffsetDateTime.now().minusDays(Math.min(dias, 3650));
        } else {
            // "Todo el histórico": una fecha anterior a cualquier pago real.
            desde = OffsetDateTime.now().minusYears(50);
        }

        List<String> estados = estadoFiltro != null
                ? List.of(estadoFiltro)
                : List.of(
                        PagoSuscripcion.ESTADO_PENDIENTE,
                        PagoSuscripcion.ESTADO_APROBADO,
                        PagoSuscripcion.ESTADO_RECHAZADO,
                        PagoSuscripcion.ESTADO_ANULADO,
                        PagoSuscripcion.ESTADO_ERROR);

        String filtro = "%" + (texto == null
                ? ""
                : texto.trim().toLowerCase(Locale.ROOT)) + "%";

        List<PagoSuscripcion> lista = repositorioPago.buscar(
                estados, desde, filtro, PageRequest.of(0, 300));

        BigDecimal aprobado = BigDecimal.ZERO;
        BigDecimal pendiente = BigDecimal.ZERO;
        int pendientes = 0;

        for (PagoSuscripcion pago : lista) {

            BigDecimal valor = pago.getValor() != null
                    ? pago.getValor()
                    : BigDecimal.ZERO;

            if (pago.estaAprobado()) {
                aprobado = aprobado.add(valor);
            } else if (PagoSuscripcion.ESTADO_PENDIENTE.equals(pago.getEstado())) {
                pendiente = pendiente.add(valor);
                pendientes++;
            }
        }

        List<PagoDto> pagos = lista.stream()
                .map(pago -> PagoDto.de(pago, nombreEmpresa(pago)))
                .toList();

        boolean conPeriodo = dias != null && dias > 0;

        ResumenPagosDto resumen = new ResumenPagosDto(
                lista.size(),
                pendientes,
                aprobado,
                pendiente,
                conPeriodo ? desde.toString() : null);

        return new PagosAdminDto(resumen, pagos);
    }

    private static String normalizarEstado(String estado) {

        if (estado == null || estado.isBlank()) {
            return null;
        }

        String limpio = estado.trim().toUpperCase(Locale.ROOT);

        return switch (limpio) {
            case PagoSuscripcion.ESTADO_PENDIENTE,
                 PagoSuscripcion.ESTADO_APROBADO,
                 PagoSuscripcion.ESTADO_RECHAZADO,
                 PagoSuscripcion.ESTADO_ANULADO,
                 PagoSuscripcion.ESTADO_ERROR -> limpio;
            default -> throw new IllegalArgumentException(
                    "Estado de pago no válido: " + estado);
        };
    }

    private void aplicarSolicitudLocal(PlanLocal plan, PlanLocalRequest solicitud,
                                       Integer idPropio) {

        if (solicitud == null) {
            throw new IllegalArgumentException("Faltan los datos del paquete");
        }

        int locales = solicitud.locales() != null ? solicitud.locales() : 0;

        if (locales < 1 || locales > 50) {
            throw new IllegalArgumentException(
                    "Los locales del paquete deben estar entre 1 y 50");
        }

        int dias = solicitud.dias() != null ? solicitud.dias() : 30;

        if (dias < 1 || dias > 3650) {
            throw new IllegalArgumentException(
                    "Los días del paquete deben estar entre 1 y 3650");
        }

        BigDecimal precio = solicitud.precio();

        if (precio == null || precio.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El precio debe ser mayor que cero");
        }

        if (precio.compareTo(MAX_VALOR) > 0) {
            throw new IllegalArgumentException("El precio es demasiado alto");
        }

        repositorioPlanLocal.findByLocales(locales).ifPresent(existente -> {
            if (idPropio == null || !existente.getIdPlanLocal().equals(idPropio)) {
                throw new IllegalArgumentException(
                        "Ya existe un paquete para " + locales + " locales");
            }
        });

        plan.setLocales(locales);
        plan.setDias(dias);
        plan.setPrecio(precio.setScale(2, RoundingMode.HALF_UP));
        plan.setDescripcion(textoONulo(solicitud.descripcion()));
        plan.setEtiqueta(textoONulo(solicitud.etiqueta()));
        plan.setActivo(solicitud.activo() == null || solicitud.activo());
        plan.setOrden(solicitud.orden() != null ? Math.max(0, solicitud.orden()) : 0);
    }

    private void aplicarSolicitud(PlanSuscripcion plan, PlanRequest solicitud,
                                  Integer idPropio) {

        if (solicitud == null) {
            throw new IllegalArgumentException("Faltan los datos del plan");
        }

        int dias = solicitud.dias() != null ? solicitud.dias() : 0;

        if (dias < MIN_DIAS || dias > MAX_DIAS) {
            throw new IllegalArgumentException(
                    "Los días deben estar entre " + MIN_DIAS + " y " + MAX_DIAS);
        }

        BigDecimal precio = solicitud.precio();

        if (precio == null || precio.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "El precio debe ser mayor que cero");
        }

        if (precio.compareTo(MAX_VALOR) > 0) {
            throw new IllegalArgumentException("El precio es demasiado alto");
        }

        BigDecimal iva = solicitud.ivaPorcentaje() != null
                ? solicitud.ivaPorcentaje()
                : BigDecimal.ZERO;

        if (iva.compareTo(BigDecimal.ZERO) < 0
                || iva.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException(
                    "El IVA debe estar entre 0 y 100 (es el porcentaje incluido "
                    + "en el precio)");
        }

        repositorioPlan.findByDias(dias).ifPresent(existente -> {
            if (idPropio == null
                    || !existente.getIdPlan().equals(idPropio)) {
                throw new IllegalArgumentException(
                        "Ya existe un plan para " + dias + " días");
            }
        });

        plan.setDias(dias);
        plan.setPrecio(precio.setScale(2, RoundingMode.HALF_UP));
        plan.setIvaPorcentaje(iva.setScale(2, RoundingMode.HALF_UP));
        plan.setDescripcion(textoONulo(solicitud.descripcion()));
        plan.setEtiqueta(textoONulo(solicitud.etiqueta()));
        plan.setPromocion(Boolean.TRUE.equals(solicitud.promocion()));
        plan.setActivo(solicitud.activo() == null || solicitud.activo());
        plan.setOrden(solicitud.orden() != null ? Math.max(0, solicitud.orden()) : 0);
    }

    /* =========================================================
       Utilidades
       ========================================================= */

    private EstadoPagoDto construirEstado(PagoSuscripcion pago, String mensaje) {

        OffsetDateTime fin = pago.getEmpresa() != null
                ? pago.getEmpresa().getFechaFinSuscripcion()
                : null;

        return new EstadoPagoDto(
                pago.getReferencia(),
                pago.getEstado(),
                pago.getDias() != null ? pago.getDias() : 0,
                pago.estaAprobado(),
                fin != null ? fin.toString() : null,
                mensaje);
    }

    private String mensajeDe(PagoSuscripcion pago) {
        return switch (pago.getEstado()) {
            case PagoSuscripcion.ESTADO_APROBADO ->
                    "Pago aprobado. Los días ya se sumaron.";
            case PagoSuscripcion.ESTADO_RECHAZADO ->
                    "El pago fue rechazado por el banco. Puedes intentarlo de nuevo.";
            case PagoSuscripcion.ESTADO_ANULADO ->
                    "El pago fue anulado. No se cobró nada.";
            case PagoSuscripcion.ESTADO_ERROR ->
                    "El pago quedó con error. Contacta al administrador.";
            default ->
                    "Estamos confirmando el pago con Wompi. Esto puede tardar unos segundos.";
        };
    }

    private String nombreEmpresa(PagoSuscripcion pago) {
        return pago.getEmpresa() != null
                ? pago.getEmpresa().getNombreEmpresa()
                : null;
    }

    /**
     * Referencia única y opaca: no revela datos del negocio y no se puede
     * reutilizar porque la base tiene un índice único.
     */
    private String generarReferencia(Integer idEmpresa) {

        for (int intento = 0; intento < 5; intento++) {

            StringBuilder referencia = new StringBuilder("INV")
                    .append(idEmpresa != null ? idEmpresa : 0)
                    .append('-')
                    .append(Long.toString(System.currentTimeMillis(), 36).toUpperCase())
                    .append('-')
                    .append(Integer.toString(aleatorio.nextInt(0x10000), 36).toUpperCase());

            String valor = referencia.toString();

            if (repositorioPago.findByReferencia(valor).isEmpty()) {
                return valor;
            }
        }

        throw new IllegalStateException(
                "No se pudo generar una referencia de pago única");
    }

    /** IVA que ya está dentro del precio, en centavos (para Wompi). */
    private static long ivaEnCentavos(BigDecimal valor, BigDecimal iva) {

        if (iva == null || iva.compareTo(BigDecimal.ZERO) <= 0) {
            return 0L;
        }

        BigDecimal factor = BigDecimal.valueOf(100).add(iva);

        return valor.multiply(iva)
                .divide(factor, 2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private static String textoONulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static String recortar(String valor) {
        if (valor == null) {
            return null;
        }
        return valor.length() <= MAX_DETALLE
                ? valor
                : valor.substring(0, MAX_DETALLE);
    }
}
