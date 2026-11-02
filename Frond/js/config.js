// js/config.js

const CONFIG = {
    // Desarrollo local (backend Spring Boot)
    DEV_URL: 'http://localhost:8080',

    // Producción.
    // Recomendado: servir el frontend en el mismo dominio que la API con
    // Nginx (location /api/ -> backend). En ese caso deja '' para usar
    // rutas relativas: /api/auth/login, /api/inventario, etc.
    // Si el backend está en otro dominio, escribe la URL completa, por
    // ejemplo 'https://api.tudominio.com'.
    PROD_URL: ''
};

// Detectar automáticamente el entorno
const BASE_URL =
    window.location.hostname === 'localhost' ||
    window.location.hostname === '127.0.0.1'
        ? CONFIG.DEV_URL
        : CONFIG.PROD_URL;
