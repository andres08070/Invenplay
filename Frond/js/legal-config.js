/* ============================================================
   InvenPlay - Datos del proveedor para los documentos legales
   ------------------------------------------------------------
   Edita ÚNICAMENTE este archivo para actualizar los datos que
   aparecen en Términos, Privacidad y Cookies.
   ============================================================ */

window.INVENPLAY_LEGAL = {
    // Nombre comercial del proveedor
    razonSocial: "InvenPlay",

    // País de operación
    direccion: "Colombia",

    // Correo de contacto para asuntos legales y de datos personales
    correo: "invenplay@gmail.com",

    // Correo para reportar incidentes de seguridad
    correoSeguridad: "invenplay@gmail.com",

    // Fecha que se muestra en los tres documentos legales.
    // Al modificarla, sube también app.legal.version-* en application.properties.
    fechaActualizacion: "05 de diciembre de 2026"
};

document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('[data-legal]').forEach(function (elemento) {
        var clave = elemento.getAttribute('data-legal');
        var valor = window.INVENPLAY_LEGAL[clave];
        if (valor) {
            elemento.textContent = valor;
        }
    });
});
