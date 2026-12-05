package com.invenplay.demo.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Traduce a JSON los errores que ocurren antes de entrar al controlador
 * cuando se sube una fotografía demasiado grande o incompleta. Sin esto el
 * navegador recibiría una página de error HTML y el formulario no podría
 * mostrar un mensaje comprensible.
 */
@RestControllerAdvice
public class ManejadorErroresSubida {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> demasiadoGrande(
            MaxUploadSizeExceededException e) {

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("success", false);
        cuerpo.put("codigo", "IMAGEN_DEMASIADO_GRANDE");
        cuerpo.put("message", "La fotografía supera el tamaño máximo permitido "
                + "para una subida (15 MB)");

        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(cuerpo);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<Map<String, Object>> datosIncompletos(Exception e) {

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("success", false);
        cuerpo.put("codigo", "SUBIDA_INCOMPLETA");
        cuerpo.put("message", "Falta la fotografía o los datos del producto. "
                + "Vuelve a seleccionar la imagen e inténtalo de nuevo");

        return ResponseEntity.badRequest().body(cuerpo);
    }
}
