package com.invenplay.demo.BD;

/**
 * Estado de la configuración de pagos que ve el administrador.
 *
 * <p>Nunca devuelve un secreto completo: solo un valor enmascarado y una
 * bandera de "configurado". La llave pública sí va completa, porque es
 * pública.</p>
 */
public record ConfiguracionPagosDto(
        String ambiente,
        String origen,
        boolean habilitado,
        boolean puedeValidarEventos,
        boolean puedeConsultar,
        boolean cifrado,
        String llavePublica,
        String secretoIntegridad,
        String secretoEventos,
        String llavePrivada,
        boolean secretoIntegridadConfigurado,
        boolean secretoEventosConfigurado,
        boolean llavePrivadaConfigurada,
        String urlApi,
        String urlRetorno,
        int vigenciaMinutos,
        String fechaActualizacion,
        String actualizadoPor,
        String mensaje
) {
}
