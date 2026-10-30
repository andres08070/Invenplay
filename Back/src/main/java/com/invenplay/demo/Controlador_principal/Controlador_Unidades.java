package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.UnidadMedida;
import com.invenplay.demo.Repositorio.RepositorioUnidadMedida;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/unidades")
public class Controlador_Unidades {

    @Autowired
    private RepositorioUnidadMedida repositorioUnidadMedida;

    /**
     * Lista las unidades de medida válidas para el desplegable del formulario.
     */
    @GetMapping
    public ResponseEntity<?> listar() {

        List<UnidadMedida> unidades = repositorioUnidadMedida.findAllByOrderByNombreAsc();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("unidades", unidades);

        return ResponseEntity.ok(respuesta);
    }
}
