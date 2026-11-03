// js/config.js

// En desarrollo la página se sirve con Live Server y el backend corre en
// el puerto 8080. La API debe usar el MISMO hostname que la página
// (localhost con localhost, 127.0.0.1 con 127.0.0.1): las cookies de
// sesión y del token CSRF pertenecen al host, y si la página está en
// 127.0.0.1 y la API en localhost, el navegador no envía la cookie y el
// inicio de sesión falla con "Token CSRF inválido o ausente".
const HOST_PAGINA = window.location.hostname;
const ES_DESARROLLO = HOST_PAGINA === 'localhost' || HOST_PAGINA === '127.0.0.1';
const PUERTO_BACKEND = '8080';

const CONFIG = {
    // Desarrollo local (backend Spring Boot)
    DEV_URL: 'http://' + (ES_DESARROLLO ? HOST_PAGINA : 'localhost')
        + ':' + PUERTO_BACKEND,

    // Producción.
    // Recomendado: servir el frontend en el mismo dominio que la API con
    // Nginx (location /api/ -> backend). En ese caso deja '' para usar
    // rutas relativas: /api/auth/login, /api/inventario, etc.
    // Si el backend está en otro dominio, escribe la URL completa, por
    // ejemplo 'https://api.tudominio.com'.
    PROD_URL: ''
};

// Detectar automáticamente el entorno
const BASE_URL = ES_DESARROLLO
    ? CONFIG.DEV_URL
    : CONFIG.PROD_URL;
