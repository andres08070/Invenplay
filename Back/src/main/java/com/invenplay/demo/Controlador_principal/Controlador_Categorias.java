package com.invenplay.demo.Controlador_principal;


import com.invenplay.demo.BD.Categoria;
import com.invenplay.demo.Repositorio.RepositorioCategoria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/categorias")
public class Controlador_Categorias {

    @Autowired
    private RepositorioCategoria repositorioCategoria;

    /**
     * Lista las categorías válidas para llenar el desplegable del formulario.
     */
    @GetMapping
    public ResponseEntity<?> listar() {

        List<Categoria> categorias = repositorioCategoria.findAllByOrderByNombreAsc();

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("categorias", categorias);

        return ResponseEntity.ok(respuesta);
    }
}
