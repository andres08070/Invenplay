/* ============================================================
   InvenPlay - Datos del proveedor para los documentos legales
   ------------------------------------------------------------
   Edita ÚNICAMENTE este archivo para actualizar los datos que
   aparecen en Términos, Privacidad y Cookies.
   ============================================================ */

window.INVENPLAY_LEGAL = {
    // Nombre o razón social del proveedor (persona natural)
    razonSocial: "Andrés Iván González Guerrero",

    // Cédula o identificación tributaria
    nit: "C.C. 1077294332",

    // Direccion completa del domicilio en Colombia
    direccion: "Calle 12 #43-81-1, La Primavera, Colombia",

    // Correo de contacto para asuntos legales y de datos personales
    correo: "andresivan0807@gmail.com",

    // Correo para reportar incidentes de seguridad (puede ser el mismo)
    correoSeguridad: "andresivan0807@gmail.com",

    // Telefono de contacto
    telefono: "+57 324 310 0882"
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
