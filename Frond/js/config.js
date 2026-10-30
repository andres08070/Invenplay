// js/config.js

const CONFIG = {
    // Desarrollo
    DEV_URL: 'http://localhost:8080',

    // Producción
    PROD_URL: 'https://tu-dominio-en-produccion.com'
};

// Detectar automáticamente el entorno
const BASE_URL =
    window.location.hostname === 'localhost' ||
    window.location.hostname === '127.0.0.1'
        ? CONFIG.DEV_URL
        : CONFIG.PROD_URL;