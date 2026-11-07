// js/config.js

// La API debe usar el MISMO hostname que la página (localhost con localhost,
// 127.0.0.1 con 127.0.0.1): las cookies de sesión y del token CSRF pertenecen
// al host, y si la página está en 127.0.0.1 y la API en localhost, el navegador
// no envía la cookie y el inicio de sesión falla con
// "Token CSRF inválido o ausente".
const HOST_PAGINA = window.location.hostname;
const PUERTO_PAGINA = window.location.port;
const PUERTO_BACKEND = '8080';

// En desarrollo el frontend se sirve con Live Server (5500) y el backend en
// 8080. Si la propia página ya viene del backend (8080), se usan rutas
// relativas para no crear un origen distinto.
const ES_DESARROLLO = (HOST_PAGINA === 'localhost' || HOST_PAGINA === '127.0.0.1')
    && PUERTO_PAGINA !== PUERTO_BACKEND;

const CONFIG = {
    // Desarrollo local (backend Spring Boot)
    DEV_URL: 'http://' + (ES_DESARROLLO ? HOST_PAGINA : 'localhost')
        + ':' + PUERTO_BACKEND,

    // Producción.
    // El frontend y la API comparten dominio: Nginx publica /api/ hacia
    // Spring Boot. Por eso se usan rutas relativas (/api/auth/login,
    // /api/inventario, etc.). Si algún día la API vive en otro dominio,
    // escribe aquí la URL completa, por ejemplo 'https://api.tudominio.com'.
    PROD_URL: ''
};

// Permite cambiar la URL sin tocar el archivo (útil en pruebas o si se
// publica la API en un subdominio distinto).
const API_URL_MANUAL = typeof window.INVENPLAY_API_URL === 'string'
    ? window.INVENPLAY_API_URL.trim()
    : '';

// Detectar automáticamente el entorno
const BASE_URL = API_URL_MANUAL || (ES_DESARROLLO ? CONFIG.DEV_URL : CONFIG.PROD_URL);
