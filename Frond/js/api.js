/* =============================================================
   InvenPlay - Cliente HTTP compartido
   -------------------------------------------------------------
   - Envía siempre la cookie de sesión (credentials: 'include').
   - Obtiene el token CSRF y lo envía en X-XSRF-TOKEN en cada
     petición que modifica datos.
   - Normaliza los errores JSON del backend.
   - Redirige al login cuando la sesión ya no es válida.
   ============================================================= */
(function (global) {
    'use strict';

    const BASE = typeof BASE_URL === 'string' ? BASE_URL : '';

    let csrfToken = null;
    let csrfEnCurso = null;

    function construirUrl(ruta) {
        if (/^https?:\/\//i.test(ruta)) return ruta;
        return BASE + ruta;
    }

    function leerCookie(nombre) {
        const coincidencia = document.cookie.match(
            new RegExp('(?:^|;\\s*)' + nombre + '=([^;]+)')
        );
        return coincidencia ? decodeURIComponent(coincidencia[1]) : '';
    }

    function enPaginaDeLogin() {
        const ruta = (window.location.pathname || '').toLowerCase();
        return ruta === '/inicio' || ruta === '/inicio.html';
    }

    /** Destino del login: ruta limpia en producción, archivo con Live Server. */
    function rutaDeLogin() {
        const desarrollo = typeof ES_DESARROLLO === 'boolean' && ES_DESARROLLO;
        return desarrollo ? 'Inicio.html' : '/inicio';
    }

    function redirigirAlLogin() {
        if (enPaginaDeLogin()) return;
        window.location.replace(rutaDeLogin());
    }

    /**
     * Devuelve un token CSRF válido. El backend lo entrega en el JSON de
     * /api/auth/csrf y además lo deja en la cookie XSRF-TOKEN.
     */
    async function obtenerTokenCsrf(forzar) {
        if (csrfToken && !forzar) return csrfToken;
        if (csrfEnCurso && !forzar) return csrfEnCurso;

        csrfEnCurso = (async () => {
            const respuesta = await fetch(construirUrl('/api/auth/csrf'), {
                method: 'GET',
                credentials: 'include',
                cache: 'no-store',
                headers: { 'Accept': 'application/json' }
            });

            if (!respuesta.ok) {
                throw new Error('No se pudo preparar la seguridad de la sesión');
            }

            const datos = await respuesta.json().catch(() => ({}));
            const token = datos.token || leerCookie('XSRF-TOKEN');

            if (!token) {
                throw new Error('El servidor no entregó el token CSRF');
            }

            csrfToken = token;
            return token;
        })();

        try {
            return await csrfEnCurso;
        } finally {
            csrfEnCurso = null;
        }
    }

    function limpiarTokenCsrf() {
        csrfToken = null;
    }

    /**
     * Realiza una petición a la API. Devuelve el objeto Response para que
     * cada pantalla decida si espera JSON o un archivo.
     */
    async function peticion(ruta, opciones) {
        opciones = opciones || {};

        const metodo = String(opciones.method || 'GET').toUpperCase();
        const headers = Object.assign(
            { 'Accept': opciones.aceptar || 'application/json' },
            opciones.headers || {}
        );

        let cuerpo = opciones.body;
        if (cuerpo !== undefined && cuerpo !== null
                && !(cuerpo instanceof FormData)
                && typeof cuerpo !== 'string'
                && !(cuerpo instanceof Blob)) {
            headers['Content-Type'] = 'application/json';
            cuerpo = JSON.stringify(cuerpo);
        }

        const modifica = metodo !== 'GET' && metodo !== 'HEAD' && metodo !== 'OPTIONS';
        if (modifica) {
            headers['X-XSRF-TOKEN'] = await obtenerTokenCsrf();
        }

        const enviar = () => fetch(construirUrl(ruta), {
            method: metodo,
            headers,
            body: cuerpo,
            credentials: 'include',
            cache: 'no-store'
        });

        let respuesta = await enviar();

        // Si el token caducó, se renueva una sola vez y se reintenta.
        if (respuesta.status === 403 && modifica && !opciones._reintentado) {
            const copia = await respuesta.clone().json().catch(() => null);

            if (!copia || copia.codigo === 'CSRF_INVALIDO') {
                const token = await obtenerTokenCsrf(true);
                headers['X-XSRF-TOKEN'] = token;

                respuesta = await fetch(construirUrl(ruta), {
                    method: metodo,
                    headers,
                    body: cuerpo,
                    credentials: 'include',
                    cache: 'no-store'
                });
            }
        }

        return respuesta;
    }

    async function leerJson(respuesta) {
        return respuesta.json().catch(() => ({}));
    }

    function crearError(respuesta, datos) {
        const error = new Error(
            (datos && datos.message) || 'Error ' + respuesta.status
        );
        error.status = respuesta.status;
        error.codigo = datos && datos.codigo;
        error.datos = datos;
        return error;
    }

    /**
     * Petición que espera JSON. Lanza un Error con status, codigo y datos.
     * Opciones:
     *   redirigir401: false  -> no redirige al login (se usa en el login)
     */
    async function json(ruta, opciones) {
        opciones = opciones || {};
        const respuesta = await peticion(ruta, opciones);
        const datos = await leerJson(respuesta);

        if (!respuesta.ok || datos.success === false) {
            if (respuesta.status === 401 && opciones.redirigir401 !== false) {
                redirigirAlLogin();
            }
            throw crearError(respuesta, datos);
        }

        return datos;
    }

    /**
     * Petición que espera un archivo (por ejemplo el PDF del reporte).
     */
    async function archivo(ruta, opciones) {
        opciones = opciones || {};
        const respuesta = await peticion(ruta, Object.assign({}, opciones, {
            aceptar: opciones.aceptar || 'application/pdf'
        }));

        if (!respuesta.ok) {
            const datos = await leerJson(respuesta);
            if (respuesta.status === 401 && opciones.redirigir401 !== false) {
                redirigirAlLogin();
            }
            throw crearError(respuesta, datos);
        }

        return {
            blob: await respuesta.blob(),
            respuesta
        };
    }

    /** Identidad de la sesión actual (usuario, empresa efectiva y rol). */
    function sesion() {
        return json('/api/auth/sesion');
    }

    /** Cierra la sesión en el servidor y limpia los datos locales. */
    async function cerrarSesion() {
        try {
            await peticion('/api/auth/logout', { method: 'POST' });
        } catch (error) {
            console.warn('No se pudo cerrar la sesión en el servidor:', error);
        } finally {
            limpiarDatosLocales();
            limpiarTokenCsrf();
            window.location.replace(rutaDeLogin());
        }
    }

    /**
     * Borra del navegador los datos que antes se usaban como prueba de
     * identidad. La sesión real vive en el servidor.
     */
    function limpiarDatosLocales() {
        [
            'isLoggedIn',
            'userId',
            'empresaId',
            'userEmail',
            'userRole',
            'userName',
            'companyNit',
            'nombreEmpresa',
            'empresaPrefijo',
            'subscriptionFechaFin',
            'inventoryTotalProductos',
            'inventoryStockBajo',
            'inventoryMovimientosHoy'
        ].forEach(clave => localStorage.removeItem(clave));
    }

    /**
     * Latido del dashboard: mientras la página privada está visible se envía
     * un latido cada 10 segundos. Si el dashboard deja de estar activo 5
     * minutos, el servidor cierra la sesión.
     */
    function esPaginaPrivada() {
        const ruta = (window.location.pathname || '').toLowerCase();

        return ruta === '/dashboard'
            || ruta === '/empresa'
            || ruta === '/administracion'
            || ruta.endsWith('dashboar-inicio.html')
            || ruta.endsWith('dashboar-empresa.html')
            || ruta.endsWith('dashboard-admin.html');
    }

    let latidoTimer = null;

    function enviarLatido() {
        if (!esPaginaPrivada() || document.visibilityState === 'hidden') {
            return;
        }

        const token = leerCookie('XSRF-TOKEN');

        try {
            fetch(construirUrl('/api/auth/latido'), {
                method: 'POST',
                credentials: 'include',
                headers: {
                    'Accept': 'application/json',
                    'X-XSRF-TOKEN': token || ''
                }
            }).then(respuesta => {
                if (respuesta.status === 401) {
                    window.location.replace(rutaDeLogin());
                }
            }).catch(() => {
                // Se reintenta en el siguiente latido.
            });
        } catch (error) {
            // Sin conexión: se reintenta en el siguiente latido.
        }
    }

    function iniciarLatido() {
        if (!esPaginaPrivada()) {
            return;
        }

        enviarLatido();
        latidoTimer = setInterval(enviarLatido, 10000);

        document.addEventListener('visibilitychange', () => {
            if (document.visibilityState === 'visible') {
                enviarLatido();

                if (!latidoTimer) {
                    latidoTimer = setInterval(enviarLatido, 10000);
                }
            } else {
                clearInterval(latidoTimer);
                latidoTimer = null;
            }
        });
    }

    /**
     * Al volver atrás con el botón del navegador se cierra la sesión.
     *
     * Se agrega una entrada al historial para que "atrás" se quede en la
     * misma página y dispare popstate, en lugar de abandonar el dashboard
     * dejando la sesión abierta. Si el navegador restaura la página desde su
     * caché (atrás/adelante), también se cierra la sesión.
     */
    function vigilarVolverAtras() {
        if (!esPaginaPrivada()) {
            return;
        }

        try {
            history.pushState({ invenplay: 'privada' }, '', window.location.href);
        } catch (error) {
            // Algunos navegadores no permiten modificar el historial.
        }

        window.addEventListener('popstate', () => {
            cerrarSesion();
        });

        window.addEventListener('pageshow', evento => {
            if (evento.persisted) {
                cerrarSesion();
            }
        });
    }

    iniciarLatido();
    vigilarVolverAtras();

    global.Api = {
        peticion,
        json,
        archivo,
        sesion,
        cerrarSesion,
        limpiarDatosLocales,
        obtenerTokenCsrf,
        limpiarTokenCsrf,
        redirigirAlLogin
    };
})(window);
