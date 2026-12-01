package com.invenplay.demo.BD;

/**
 * Cuerpo para guardar la configuración de pagos desde el panel.
 *
 * <p>Un secreto en blanco significa "no cambiar": así el administrador puede
 * ajustar el ambiente o la URL de retorno sin volver a escribir las llaves.</p>
 */
public record ConfiguracionPagosRequest(
        String ambiente,
        String llavePublica,
        String secretoIntegridad,
        String secretoEventos,
        String llavePrivada,
        String urlRetorno,
        Integer vigenciaMinutos
) {
}
