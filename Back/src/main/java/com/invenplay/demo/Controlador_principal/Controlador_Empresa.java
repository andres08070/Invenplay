package com.invenplay.demo.Controlador_principal;

import com.invenplay.demo.Servicio.EmpresaServicio;
import com.invenplay.demo.config.SesionActual;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints del panel de la cuenta de empresa. La empresa se toma siempre
 * de la sesión: no se aceptan ids de empresa por parámetro.
 */
@RestController
@RequestMapping("/api/empresa")
public class Controlador_Empresa {

    @Autowired
    private EmpresaServicio empresaServicio;

    @Autowired
    private SesionActual sesionActual;

    /**
     * Empleados que pertenecen a la empresa de la sesión.
     */
    @GetMapping("/empleados")
    public ResponseEntity<?> listarEmpleados() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("success", true);
        respuesta.put("empleados",
                empresaServicio.listarEmpleados(sesionActual.idEmpresa()));
        return ResponseEntity.ok(respuesta);
    }
}
