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
    correoSeguridad: "invenplay@gmail.com"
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
