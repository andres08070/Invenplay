/* =============================================================
   InvenPlay - Panel de administración: membresías, pagos y llaves
   -------------------------------------------------------------
   Tres vistas nuevas del panel:

     * Membresías: crear y editar los planes de suscripción.
     * Pagos: listar y filtrar los pagos recibidos.
     * Llaves: cargar la configuración de Wompi sin tocar archivos.

   Se carga después de admin.js y reutiliza sus utilidades
   (peticion, mostrarToast) y el objeto Api.
   ============================================================= */
(function () {
    'use strict';

    const $ = id => document.getElementById(id);

    const MONEDA = new Intl.NumberFormat('es-CO', {
        style: 'currency',
        currency: 'COP',
        maximumFractionDigits: 0
    });

    const TITULOS = {
        usuarios: 'Usuarios',
        membresias: 'Membresías',
        pagos: 'Pagos',
        llaves: 'Llaves de Wompi'
    };

    const ESTADOS = {
        PENDIENTE: 'Pendiente',
        APROBADO: 'Aprobado',
        RECHAZADO: 'Rechazado',
        ANULADO: 'Anulado',
        ERROR: 'Error'
    };

    const MEDIOS = {
        PSE: 'PSE',
        CARD: 'Tarjeta',
        NEQUI: 'Nequi',
        BANCOLOMBIA_TRANSFER: 'Bancolombia',
        BANCOLOMBIA_QR: 'QR Bancolombia',
        BANC_COLLECT: 'Corresponsal',
        DAVIPLATA: 'Daviplata',
        SU_PLUS_PAY: 'SU+Pay'
    };

    let planes = [];
    let planesLocal = [];
    let temporizadorBusqueda = null;

    /* -------------------------------------------------------------
       Utilidades
       ------------------------------------------------------------- */
    function crearNodo(etiqueta, clase, texto) {
        const nodo = document.createElement(etiqueta);
        if (clase) nodo.className = clase;
        if (texto !== undefined && texto !== null) nodo.textContent = texto;
        return nodo;
    }

    function mensaje(elemento, texto, tipo = '') {
        if (!elemento) return;
        elemento.textContent = texto || '';
        elemento.className = 'config-message' + (tipo ? ' ' + tipo : '');
    }

    function fechaHora(valor) {
        if (!valor) return '—';

        const fecha = new Date(valor);
        if (Number.isNaN(fecha.getTime())) return '—';

        return fecha.toLocaleString('es-CO', {
            day: '2-digit',
            month: 'short',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    }

    function dinero(valor) {
        return MONEDA.format(Number(valor) || 0);
    }

    /* -------------------------------------------------------------
       Navegación entre vistas
       ------------------------------------------------------------- */
    function mostrarVista(nombre) {
        const destino = 'vista-' + nombre;
        if (!$(destino)) return;

        document.querySelectorAll('.sidebar-menu a[data-vista]').forEach(enlace => {
            const activo = enlace.dataset.vista === nombre;
            enlace.classList.toggle('active', activo);
            if (activo) {
                enlace.setAttribute('aria-current', 'page');
            } else {
                enlace.removeAttribute('aria-current');
            }
        });

        document.querySelectorAll('.admin-vista').forEach(vista => {
            vista.classList.toggle('active', vista.id === destino);
        });

        const titulo = $('adminTitulo');
        if (titulo) titulo.textContent = TITULOS[nombre] || 'Administración';

        const sidebar = $('sidebar');
        if (sidebar) sidebar.classList.remove('open');

        if (nombre === 'membresias') {
            cargarPlanes();
            cargarPlanesLocal();
        }
        if (nombre === 'pagos') cargarPagos();
        if (nombre === 'llaves') cargarLlaves();
    }

    /* =============================================================
       MEMBRESÍAS
       ============================================================= */
    async function cargarPlanes() {
        const lista = $('planesLista');
        if (!lista) return;

        try {
            const datos = await peticion('/api/admin/planes');
            planes = datos.planes || [];
            pintarPlanes();
        } catch (error) {
            console.error('No se pudieron cargar los planes:', error);
            planes = [];
            lista.innerHTML = '';
            lista.appendChild(crearNodo('p', 'empty-row',
                'No se pudieron cargar los planes.'));
            mostrarToast('No se pudieron cargar los planes', 'error');
        }
    }

    function pintarPlanes() {
        const lista = $('planesLista');
        if (!lista) return;

        lista.innerHTML = '';

        if (!planes.length) {
            lista.appendChild(crearNodo('p', 'empty-row',
                'Todavía no hay planes. Crea el primero con "Nuevo plan".'));
            return;
        }

        planes.forEach(plan => {
            const tarjeta = crearNodo('article',
                'plan-admin'
                + (plan.activo ? '' : ' inactivo')
                + (plan.promocion ? ' es-promo' : ''));

            const cabecera = crearNodo('div', 'plan-admin-header');
            cabecera.appendChild(crearNodo('h3', 'plan-admin-titulo',
                plan.descripcion || (plan.dias + ' días')));
            cabecera.appendChild(crearNodo('span',
                'plan-estado ' + (plan.activo ? 'activo' : 'inactivo'),
                plan.activo ? 'Activo' : 'Inactivo'));
            tarjeta.appendChild(cabecera);

            if (plan.promocion) {
                tarjeta.appendChild(crearNodo('span', 'plan-promo-badge',
                    'En promoción'));
            }

            tarjeta.appendChild(crearNodo('div', 'plan-admin-precio',
                dinero(plan.precio)));
            tarjeta.appendChild(crearNodo('div', 'plan-admin-detalle',
                plan.dias + ' días · ' + dinero(plan.precioDia) + ' por día'));

            if (plan.etiqueta) {
                tarjeta.appendChild(crearNodo('span', 'plan-admin-etiqueta',
                    plan.etiqueta));
            }

            if (Number(plan.ivaPorcentaje) > 0) {
                tarjeta.appendChild(crearNodo('small', 'plan-admin-iva',
                    'IVA incluido: ' + Number(plan.ivaPorcentaje) + '%'));
            }

            const acciones = crearNodo('div', 'plan-admin-acciones');

            const editar = crearNodo('button', 'btn btn-secondary btn-small', 'Editar');
            editar.type = 'button';
            editar.addEventListener('click', () => abrirFormularioPlan(plan));

            const eliminar = crearNodo('button', 'btn btn-peligro btn-small', 'Eliminar');
            eliminar.type = 'button';
            eliminar.addEventListener('click', () => eliminarPlan(plan));

            acciones.appendChild(editar);
            acciones.appendChild(eliminar);
            tarjeta.appendChild(acciones);

            lista.appendChild(tarjeta);
        });
    }

    function abrirFormularioPlan(plan) {
        plan = plan || null;

        $('planId').value = plan ? plan.idPlan : '';
        $('planDias').value = plan ? plan.dias : '';
        $('planPrecio').value = plan ? Number(plan.precio) : '';
        $('planDescripcion').value = plan ? (plan.descripcion || '') : '';
        $('planEtiqueta').value = plan ? (plan.etiqueta || '') : '';
        $('planActivo').checked = plan ? Boolean(plan.activo) : true;
        $('planPromocion').checked = plan ? Boolean(plan.promocion) : false;
        $('planIva').value = plan ? Number(plan.ivaPorcentaje) : 0;
        $('planOrden').value = plan ? plan.orden : 0;

        actualizarPreviewPromo();

        $('planFormTitle').textContent = plan ? 'Editar plan' : 'Nuevo plan';
        mensaje($('planMensaje'), '');

        actualizarResumenPlan();
        marcarPreset(plan ? plan.dias : null);

        $('planModal').classList.add('show');
        $('planDias').focus();
    }

    function cerrarFormularioPlan() {
        const modal = $('planModal');
        if (modal) modal.classList.remove('show');
        mensaje($('planMensaje'), '');
    }

    /** Refleja el estado de la promoción en el distintivo de la vista previa. */
    function actualizarPreviewPromo() {
        const caja = $('planPromoBox');
        const casilla = $('planPromocion');

        if (caja && casilla) {
            caja.classList.toggle('activo', casilla.checked);
        }
    }

    function marcarPreset(dias) {
        document.querySelectorAll('.plan-presets button').forEach(boton => {
            boton.classList.toggle('activo', Number(boton.dataset.dias) === Number(dias));
        });
    }

    function actualizarResumenPlan() {
        const resumen = $('planResumen');
        if (!resumen) return;

        const dias = Number($('planDias').value);
        const precio = Number($('planPrecio').value);

        if (!Number.isFinite(dias) || !Number.isFinite(precio) || dias <= 0 || precio <= 0) {
            resumen.textContent = 'Completa los días y el precio.';
            resumen.className = 'plan-resumen';
            return;
        }

        const porDia = precio / dias;
        let texto = dinero(precio) + ' por ' + dias + ' días · '
            + dinero(porDia) + ' por día';

        const mensual = planes.find(plan => Number(plan.dias) === 30);

        if (mensual && Number(mensual.idPlan) !== Number($('planId').value)
                && dias !== 30 && Number(mensual.precio) > 0) {

            const referencia = Number(mensual.precio) / 30 * dias;

            if (referencia > precio) {
                const ahorro = Math.round((1 - precio / referencia) * 100);
                texto += ' · ' + ahorro + '% menos que ' + (dias / 30).toFixed(dias % 30 === 0 ? 0 : 1)
                    + ' veces el plan mensual';
            }
        }

        resumen.textContent = texto;
        resumen.className = 'plan-resumen valido';
    }

    async function guardarPlan(evento) {
        evento.preventDefault();

        const id = $('planId').value;
        const dias = Number($('planDias').value);
        const precio = Number($('planPrecio').value);
        const iva = Number($('planIva').value);
        const orden = Number($('planOrden').value);
        const caja = $('planMensaje');

        if (!Number.isInteger(dias) || dias < 1 || dias > 3650) {
            mensaje(caja, 'Los días deben ser un entero entre 1 y 3650.', 'error');
            return;
        }

        if (!Number.isFinite(precio) || precio <= 0) {
            mensaje(caja, 'Escribe un precio mayor que cero.', 'error');
            return;
        }

        if (!Number.isFinite(iva) || iva < 0 || iva > 100) {
            mensaje(caja, 'El IVA debe estar entre 0 y 100.', 'error');
            return;
        }

        const cuerpo = {
            dias,
            precio,
            ivaPorcentaje: iva,
            descripcion: $('planDescripcion').value.trim(),
            etiqueta: $('planEtiqueta').value.trim(),
            promocion: $('planPromocion').checked,
            activo: $('planActivo').checked,
            orden: Number.isFinite(orden) ? Math.max(0, Math.trunc(orden)) : 0
        };

        const boton = $('guardarPlanBtn');
        boton.disabled = true;
        boton.textContent = 'Guardando...';

        try {
            const datos = await peticion(
                id ? '/api/admin/planes/' + id : '/api/admin/planes',
                { method: id ? 'PUT' : 'POST', body: cuerpo });

            mostrarToast(datos.message || 'Plan guardado', 'success');
            cerrarFormularioPlan();
            await cargarPlanes();

        } catch (error) {
            mensaje(caja, error.message, 'error');
        } finally {
            boton.disabled = false;
            boton.textContent = 'Guardar plan';
        }
    }

    async function eliminarPlan(plan) {
        const confirmado = confirm(
            '¿Eliminar el plan de ' + plan.dias + ' días?\n\n'
            + 'Las empresas dejarán de verlo. Los pagos ya hechos no se tocan.');

        if (!confirmado) return;

        try {
            const datos = await peticion('/api/admin/planes/' + plan.idPlan,
                { method: 'DELETE' });

            mostrarToast(datos.message || 'Plan eliminado', 'success');
            await cargarPlanes();

        } catch (error) {
            mostrarToast(error.message, 'error');
        }
    }

    /* =============================================================
       LOCALES ADICIONALES
       ============================================================= */
    async function cargarPlanesLocal() {
        try {
            const datos = await peticion('/api/admin/planes-local');
            planesLocal = datos.planes || [];
            pintarPlanesLocal();
        } catch (error) {
            console.error('No se pudieron cargar los paquetes de locales:', error);
            planesLocal = [];
            const lista = $('planesLocalLista');
            if (lista) {
                lista.innerHTML = '';
                lista.appendChild(crearNodo('p', 'empty-row',
                    'No se pudieron cargar los paquetes.'));
            }
        }
    }

    function pintarPlanesLocal() {
        const lista = $('planesLocalLista');
        if (!lista) return;

        lista.innerHTML = '';

        if (!planesLocal.length) {
            lista.appendChild(crearNodo('p', 'empty-row',
                'Todavía no hay paquetes de locales.'));
            return;
        }

        planesLocal.forEach(plan => {
            const tarjeta = crearNodo('article',
                'plan-admin' + (plan.activo ? '' : ' inactivo'));

            const cabecera = crearNodo('div', 'plan-admin-header');
            cabecera.appendChild(crearNodo('h3', 'plan-admin-titulo',
                plan.locales === 1 ? '1 local' : plan.locales + ' locales'));
            cabecera.appendChild(crearNodo('span',
                'plan-estado ' + (plan.activo ? 'activo' : 'inactivo'),
                plan.activo ? 'Activo' : 'Inactivo'));
            tarjeta.appendChild(cabecera);

            tarjeta.appendChild(crearNodo('div', 'plan-admin-precio',
                dinero(plan.precio)));
            tarjeta.appendChild(crearNodo('div', 'plan-admin-detalle',
                plan.dias + ' días · ' + dinero(plan.precioLocal) + ' por local'
                + (plan.descripcion ? ' · ' + plan.descripcion : '')));

            if (plan.etiqueta) {
                tarjeta.appendChild(crearNodo('span', 'plan-admin-etiqueta',
                    plan.etiqueta));
            }

            const acciones = crearNodo('div', 'plan-admin-acciones');

            const editar = crearNodo('button', 'btn btn-secondary btn-small', 'Editar');
            editar.type = 'button';
            editar.addEventListener('click', () => abrirFormularioPlanLocal(plan));

            const eliminar = crearNodo('button', 'btn btn-peligro btn-small', 'Eliminar');
            eliminar.type = 'button';
            eliminar.addEventListener('click', () => eliminarPlanLocal(plan));

            acciones.appendChild(editar);
            acciones.appendChild(eliminar);
            tarjeta.appendChild(acciones);

            lista.appendChild(tarjeta);
        });
    }

    function abrirFormularioPlanLocal(plan) {
        plan = plan || null;

        $('planLocalId').value = plan ? plan.idPlanLocal : '';
        $('planLocalLocales').value = plan ? plan.locales : '';
        $('planLocalDias').value = plan ? plan.dias : 30;
        $('planLocalPrecio').value = plan ? Number(plan.precio) : '';
        $('planLocalDescripcion').value = plan ? (plan.descripcion || '') : '';
        $('planLocalEtiqueta').value = plan ? (plan.etiqueta || '') : '';
        $('planLocalActivo').checked = plan ? Boolean(plan.activo) : true;
        $('planLocalOrden').value = plan ? plan.orden : 0;

        $('planLocalFormTitle').textContent = plan ? 'Editar paquete' : 'Nuevo paquete';
        mensaje($('planLocalMensaje'), '');

        actualizarResumenPlanLocal();
        $('planLocalModal').classList.add('show');
        $('planLocalLocales').focus();
    }

    function cerrarFormularioPlanLocal() {
        const modal = $('planLocalModal');
        if (modal) modal.classList.remove('show');
        mensaje($('planLocalMensaje'), '');
    }

    function actualizarResumenPlanLocal() {
        const resumen = $('planLocalResumen');
        if (!resumen) return;

        const locales = Number($('planLocalLocales').value);
        const dias = Number($('planLocalDias').value);
        const precio = Number($('planLocalPrecio').value);

        if (!Number.isFinite(locales) || !Number.isFinite(precio)
                || locales <= 0 || precio <= 0) {
            resumen.textContent = 'Completa los locales y el precio.';
            resumen.className = 'plan-resumen';
            return;
        }

        resumen.textContent = dinero(precio) + ' por ' + locales
            + (locales === 1 ? ' local durante ' : ' locales durante ') + (Number.isFinite(dias) && dias > 0 ? dias : 30)
            + ' días · ' + dinero(precio / locales) + ' por local';
        resumen.className = 'plan-resumen valido';
    }

    async function guardarPlanLocal(evento) {
        evento.preventDefault();

        const id = $('planLocalId').value;
        const locales = Number($('planLocalLocales').value);
        const dias = Number($('planLocalDias').value);
        const precio = Number($('planLocalPrecio').value);
        const orden = Number($('planLocalOrden').value);
        const caja = $('planLocalMensaje');

        if (!Number.isInteger(locales) || locales < 1 || locales > 50) {
            mensaje(caja, 'Los locales deben ser un entero entre 1 y 50.', 'error');
            return;
        }

        if (!Number.isInteger(dias) || dias < 1 || dias > 3650) {
            mensaje(caja, 'Los días deben ser un entero entre 1 y 3650.', 'error');
            return;
        }

        if (!Number.isFinite(precio) || precio <= 0) {
            mensaje(caja, 'Escribe un precio mayor que cero.', 'error');
            return;
        }

        const cuerpo = {
            locales,
            dias,
            precio,
            descripcion: $('planLocalDescripcion').value.trim(),
            etiqueta: $('planLocalEtiqueta').value.trim(),
            activo: $('planLocalActivo').checked,
            orden: Number.isFinite(orden) ? Math.max(0, Math.trunc(orden)) : 0
        };

        const boton = $('guardarPlanLocalBtn');
        boton.disabled = true;
        boton.textContent = 'Guardando...';

        try {
            const datos = await peticion(
                id ? '/api/admin/planes-local/' + id : '/api/admin/planes-local',
                { method: id ? 'PUT' : 'POST', body: cuerpo });

            mostrarToast(datos.message || 'Paquete guardado', 'success');
            cerrarFormularioPlanLocal();
            await cargarPlanesLocal();

        } catch (error) {
            mensaje(caja, error.message, 'error');
        } finally {
            boton.disabled = false;
            boton.textContent = 'Guardar paquete';
        }
    }

    async function eliminarPlanLocal(plan) {
        const confirmado = confirm(
            '¿Eliminar el paquete de ' + plan.locales
        + (plan.locales === 1 ? ' local?\n\n' : ' locales?\n\n')
            + 'Las empresas dejarán de verlo. Las compras ya hechas no se tocan.');

        if (!confirmado) return;

        try {
            const datos = await peticion('/api/admin/planes-local/' + plan.idPlanLocal,
                { method: 'DELETE' });

            mostrarToast(datos.message || 'Paquete eliminado', 'success');
            await cargarPlanesLocal();

        } catch (error) {
            mostrarToast(error.message, 'error');
        }
    }

    /* =============================================================
       PAGOS
       ============================================================= */
    function filtrosPagos() {
        return {
            estado: $('pagoEstado').value,
            texto: $('pagoBusqueda').value.trim(),
            dias: $('pagoDias').value
        };
    }

    async function cargarPagos() {
        const cuerpo = $('pagosTabla');
        if (!cuerpo) return;

        const filtros = filtrosPagos();

        const consulta = new URLSearchParams();
        if (filtros.estado) consulta.set('estado', filtros.estado);
        if (filtros.texto) consulta.set('texto', filtros.texto);
        if (filtros.dias) consulta.set('dias', filtros.dias);

        try {
            const datos = await peticion('/api/admin/pagos?' + consulta.toString());
            pintarResumenPagos(datos.resumen || {});
            pintarPagos(datos.pagos || []);

        } catch (error) {
            console.error('No se pudieron cargar los pagos:', error);
            cuerpo.innerHTML = '';
            const fila = crearNodo('tr');
            const celda = crearNodo('td', 'empty-row', 'No se pudieron cargar los pagos.');
            celda.colSpan = 7;
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
            mostrarToast('No se pudieron cargar los pagos', 'error');
        }
    }

    function pintarResumenPagos(resumen) {
        const contenedor = $('pagosResumen');
        if (!contenedor) return;

        contenedor.innerHTML = '';

        const tarjetas = [
            {
                etiqueta: 'Pagos encontrados',
                valor: String(resumen.cantidad || 0),
                nota: resumen.desde ? 'Desde ' + String(resumen.desde).slice(0, 10) : 'Todo el histórico'
            },
            {
                etiqueta: 'Cobrado (aprobado)',
                valor: dinero(resumen.aprobado),
                nota: 'Suma de pagos aprobados',
                tono: 'ok'
            },
            {
                etiqueta: 'Pendiente',
                valor: dinero(resumen.pendiente),
                nota: (resumen.pendientes || 0) + ((resumen.pendientes || 0) === 1 ? ' pago por confirmar' : ' pagos por confirmar'),
                tono: 'warn'
            }
        ];

        tarjetas.forEach(tarjeta => {
            const nodo = crearNodo('div', 'pago-resumen-card' + (tarjeta.tono ? ' ' + tarjeta.tono : ''));
            nodo.appendChild(crearNodo('span', 'etiqueta', tarjeta.etiqueta));
            nodo.appendChild(crearNodo('strong', 'valor', tarjeta.valor));
            nodo.appendChild(crearNodo('small', 'nota', tarjeta.nota));
            contenedor.appendChild(nodo);
        });
    }

    function pintarPagos(pagos) {
        const cuerpo = $('pagosTabla');
        if (!cuerpo) return;

        cuerpo.innerHTML = '';

        if (!pagos.length) {
            const fila = crearNodo('tr');
            const celda = crearNodo('td', 'empty-row',
                'No hay pagos con esos filtros.');
            celda.colSpan = 7;
            fila.appendChild(celda);
            cuerpo.appendChild(fila);
            return;
        }

        pagos.forEach(pago => {
            const fila = crearNodo('tr');

            fila.appendChild(crearNodo('td', null, fechaHora(pago.fechaCreacion)));
            fila.appendChild(crearNodo('td', 'plan-admin-empresa', pago.empresa || '—'));
            fila.appendChild(crearNodo('td', 'plan-admin-ref', pago.referencia || '—'));

            const concepto = String(pago.tipo || 'SUSCRIPCION') === 'LOCALES'
                ? (pago.locales || 0) + ((pago.locales || 0) === 1 ? ' local' : ' locales')
                : (pago.dias || 0) + ' días';
            fila.appendChild(crearNodo('td', null, concepto));

            fila.appendChild(crearNodo('td', null, dinero(pago.valor)));

            const medio = crearNodo('td');
            medio.appendChild(crearNodo('span', 'plan-estado',
                MEDIOS[pago.metodoPago] || pago.metodoPago || '—'));
            fila.appendChild(medio);

            const estado = crearNodo('td');
            estado.appendChild(crearNodo('span',
                'plan-estado ' + String(pago.estado || '').toLowerCase(),
                ESTADOS[pago.estado] || pago.estado || '—'));
            fila.appendChild(estado);

            cuerpo.appendChild(fila);
        });
    }

    /* =============================================================
       LLAVES DE WOMPI
       ============================================================= */
    async function cargarLlaves() {
        try {
            const datos = await peticion('/api/admin/pagos/configuracion');
            pintarLlaves(datos.configuracion || {});
        } catch (error) {
            console.error('No se pudo cargar la configuración de pagos:', error);
            mostrarToast('No se pudo cargar la configuración de pagos', 'error');
        }
    }

    function pintarLlaves(configuracion) {
        $('llaveAmbiente').value = configuracion.ambiente || 'PRUEBAS';
        $('llavePublica').value = configuracion.llavePublica || '';
        $('llaveRetorno').value = configuracion.urlRetorno || '';
        $('llaveVigencia').value = configuracion.vigenciaMinutos || 30;

        // Los secretos no viajan al navegador: se dejan vacíos y se muestra
        // un resumen enmascarado como ayuda.
        ['llaveIntegridad', 'llaveEventos', 'llavePrivada'].forEach(id => {
            $(id).value = '';
        });

        ayuda('llavePublicaAyuda', configuracion.llavePublica
            ? 'Guardada.'
            : 'Falta la llave pública.');
        ayuda('llaveIntegridadAyuda', configuracion.secretoIntegridad
            ? 'Guardado: ' + configuracion.secretoIntegridad + '. Déjalo vacío para no cambiarlo.'
            : 'Falta el secreto de integridad.');
        ayuda('llaveEventosAyuda', configuracion.secretoEventos
            ? 'Guardado: ' + configuracion.secretoEventos + '. Déjalo vacío para no cambiarlo.'
            : 'Falta el secreto de eventos.');
        ayuda('llavePrivadaAyuda', configuracion.llavePrivada
            ? 'Guardada: ' + configuracion.llavePrivada + '. Solo se usa para conciliar pagos.'
            : 'Opcional. Sin ella, la conciliación por API queda desactivada.');

        const urlEventos = $('llaveUrlEventos');
        if (urlEventos) {
            urlEventos.textContent = window.location.origin + '/api/pagos/wompi/eventos';
        }

        pintarEstadoLlaves(configuracion);
    }

    function ayuda(id, texto) {
        const nodo = $(id);
        if (nodo) nodo.textContent = texto;
    }

    function pintarEstadoLlaves(configuracion) {
        const contenedor = $('llavesEstado');
        if (!contenedor) return;

        contenedor.innerHTML = '';
        contenedor.className = 'llaves-estado '
            + (configuracion.habilitado ? 'ok' : 'warn');

        const titulo = configuracion.habilitado
            ? 'Cobro en línea activo'
            : 'Cobro en línea sin configurar';

        contenedor.appendChild(crearNodo('strong', null, titulo));

        const detalles = [];

        if (configuracion.origen === 'PANEL') {
            detalles.push('Llaves guardadas en el panel');
        } else if (configuracion.origen === 'ENTORNO') {
            detalles.push('Usando variables de entorno del servidor');
        } else {
            detalles.push('Sin llaves');
        }

        if (configuracion.ambiente === 'PRODUCCION') {
            detalles.push('Ambiente de producción (dinero real)');
        } else {
            detalles.push('Ambiente de pruebas (sandbox)');
        }

        if (configuracion.puedeValidarEventos) {
            detalles.push('Webhook verificable');
        }

        if (configuracion.puedeConsultar) {
            detalles.push('Conciliación por API disponible');
        }

        if (!configuracion.cifrado) {
            detalles.push('Sin cifrado');
        }

        contenedor.appendChild(crearNodo('span', null, detalles.join(' · ')));

        if (configuracion.mensaje) {
            contenedor.appendChild(crearNodo('span', 'llaves-alerta', configuracion.mensaje));
        }

        if (configuracion.fechaActualizacion) {
            contenedor.appendChild(crearNodo('small', null,
                'Actualizado ' + fechaHora(configuracion.fechaActualizacion)
                + (configuracion.actualizadoPor ? ' por ' + configuracion.actualizadoPor : '')));
        }
    }

    async function guardarLlaves(evento) {
        evento.preventDefault();

        const caja = $('llavesMensaje');
        const boton = $('guardarLlavesBtn');

        const cuerpo = {
            ambiente: $('llaveAmbiente').value,
            llavePublica: $('llavePublica').value.trim(),
            secretoIntegridad: $('llaveIntegridad').value.trim(),
            secretoEventos: $('llaveEventos').value.trim(),
            llavePrivada: $('llavePrivada').value.trim(),
            urlRetorno: $('llaveRetorno').value.trim(),
            vigenciaMinutos: Number($('llaveVigencia').value) || 30
        };

        boton.disabled = true;
        boton.textContent = 'Guardando...';
        mensaje(caja, '');

        try {
            const datos = await peticion('/api/admin/pagos/configuracion',
                { method: 'PUT', body: cuerpo });

            mensaje(caja, datos.message || 'Llaves guardadas.', 'success');
            mostrarToast(datos.message || 'Llaves guardadas', 'success');
            pintarLlaves(datos.configuracion || {});

        } catch (error) {
            mensaje(caja, error.message, 'error');
        } finally {
            boton.disabled = false;
            boton.textContent = 'Guardar llaves';
        }
    }

    async function restablecerLlaves() {
        const confirmado = confirm(
            '¿Quitar las llaves guardadas en el panel?\n\n'
            + 'Se volverán a usar las variables de entorno del servidor. '
            + 'Si no hay variables, el cobro en línea queda desactivado.');

        if (!confirmado) return;

        try {
            const datos = await peticion('/api/admin/pagos/configuracion',
                { method: 'DELETE' });

            mostrarToast(datos.message || 'Configuración restablecida', 'success');
            mensaje($('llavesMensaje'), datos.message || '', 'success');
            pintarLlaves(datos.configuracion || {});

        } catch (error) {
            mostrarToast(error.message, 'error');
        }
    }

    /* =============================================================
       Eventos
       ============================================================= */
    function registrarEventos() {

        document.querySelectorAll('.sidebar-menu a[data-vista]').forEach(enlace => {
            enlace.addEventListener('click', evento => {
                evento.preventDefault();
                mostrarVista(enlace.dataset.vista);
            });
        });

        // Membresías
        $('nuevoPlanBtn').addEventListener('click', () => abrirFormularioPlan(null));
        $('closePlanModal').addEventListener('click', cerrarFormularioPlan);
        $('cancelarPlanBtn').addEventListener('click', cerrarFormularioPlan);

        $('planForm').addEventListener('submit', guardarPlan);

        $('planPromocion').addEventListener('change', actualizarPreviewPromo);

        ['planDias', 'planPrecio'].forEach(id => {
            $(id).addEventListener('input', actualizarResumenPlan);
        });

        $('planModal').addEventListener('click', evento => {
            if (evento.target === $('planModal')) cerrarFormularioPlan();
        });

        // Paquetes de locales
        $('nuevoPlanLocalBtn').addEventListener('click',
            () => abrirFormularioPlanLocal(null));
        $('closePlanLocalModal').addEventListener('click', cerrarFormularioPlanLocal);
        $('cancelarPlanLocalBtn').addEventListener('click', cerrarFormularioPlanLocal);
        $('planLocalForm').addEventListener('submit', guardarPlanLocal);

        ['planLocalLocales', 'planLocalPrecio'].forEach(id => {
            $(id).addEventListener('input', actualizarResumenPlanLocal);
        });

        $('planLocalModal').addEventListener('click', evento => {
            if (evento.target === $('planLocalModal')) cerrarFormularioPlanLocal();
        });

        document.querySelectorAll('.plan-presets button').forEach(boton => {
            boton.addEventListener('click', () => {
                $('planDias').value = boton.dataset.dias;
                if (!$('planDescripcion').value.trim()) {
                    $('planDescripcion').value = boton.dataset.desc || '';
                }
                marcarPreset(boton.dataset.dias);
                actualizarResumenPlan();
            });
        });

        // Pagos
        $('pagoEstado').addEventListener('change', cargarPagos);
        $('pagoDias').addEventListener('change', cargarPagos);
        $('pagoActualizarBtn').addEventListener('click', cargarPagos);

        $('pagoBusqueda').addEventListener('input', () => {
            clearTimeout(temporizadorBusqueda);
            temporizadorBusqueda = setTimeout(cargarPagos, 350);
        });

        // Llaves
        $('llavesForm').addEventListener('submit', guardarLlaves);
        $('restablecerLlavesBtn').addEventListener('click', restablecerLlaves);

        document.addEventListener('keydown', evento => {
            if (evento.key === 'Escape'
                    && $('planModal').classList.contains('show')) {
                cerrarFormularioPlan();
            }
        });
    }

    registrarEventos();
})();
