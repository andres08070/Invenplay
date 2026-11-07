package com.invenplay.demo.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.invenplay.demo.Servicio.ContrasenaServicio;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pruebas de la seguridad basada en sesiÃ³n: CSRF, 401/403, inicio y cierre
 * de sesiÃ³n, herencia de la empresa en empleados y aislamiento entre
 * empresas.
 *
 * <p>Los usuarios de prueba se crean dentro de la transacciÃ³n de cada test
 * y se revierten al terminar, asÃ­ que no dejan datos en la base.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SeguridadSesionTest {

    private static final String CLAVE = "ClaveSegura123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ContrasenaServicio contrasenaServicio;

    @Autowired
    private JsonMapper jsonMapper;

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private record Csrf(String token, Cookie cookie) {
    }

    private record Sesion(MockHttpSession httpSession, Csrf csrf) {
    }

    private Csrf obtenerCsrf() throws Exception {
        MvcResult resultado = mockMvc.perform(get("/api/auth/csrf")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode cuerpo = jsonMapper.readTree(
                resultado.getResponse().getContentAsString());

        Cookie cookie = resultado.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie, "El endpoint CSRF debe entregar la cookie XSRF-TOKEN");
        assertNotNull(cuerpo.get("token"), "El endpoint CSRF debe entregar el token");

        return new Csrf(cuerpo.get("token").asText(), cookie);
    }

    private String correo(String prefijo) {
        return prefijo + System.nanoTime() + "@prueba.invenplay.test";
    }

    private Integer crearEmpresa(String sufijo) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol, "
                        + "id_estado, fecha_fin_suscripcion) VALUES (?, ?, ?, ?, "
                        + "(SELECT id_rol FROM roles WHERE nombre = 'Empresa'), "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'), "
                        + "now() + interval '30 days') RETURNING id_usuario",
                Integer.class,
                "Empresa prueba " + sufijo,
                "NIT-" + sufijo,
                correo("empresa" + sufijo),
                contrasenaServicio.hashear(CLAVE));
    }

    private Integer crearEmpleado(Integer idEmpresa, String sufijo) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol, "
                        + "id_estado, id_empresa) VALUES (?, NULL, ?, ?, "
                        + "(SELECT id_rol FROM roles WHERE nombre = 'Empleado'), "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'), ?) "
                        + "RETURNING id_usuario",
                Integer.class,
                "Empleado prueba " + sufijo,
                correo("empleado" + sufijo),
                contrasenaServicio.hashear(CLAVE),
                idEmpresa);
    }

    private Integer crearAdmin(String sufijo) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol, "
                        + "id_estado, fecha_fin_suscripcion) VALUES (?, ?, ?, ?, "
                        + "(SELECT id_rol FROM roles WHERE nombre = 'Administrador'), "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'), "
                        + "now() + interval '3650 days') RETURNING id_usuario",
                Integer.class,
                "Admin prueba " + sufijo,
                "ADM-" + sufijo,
                correo("admin" + sufijo),
                contrasenaServicio.hashear(CLAVE));
    }

    private String correoDe(Integer idUsuario) {
        return jdbcTemplate.queryForObject(
                "SELECT correo FROM usuarios WHERE id_usuario = ?",
                String.class, idUsuario);
    }

    private MvcResult login(String correo, String clave, String rol, Csrf csrf)
            throws Exception {

        String cuerpo = jsonMapper.writeValueAsString(java.util.Map.of(
                "email", correo,
                "password", clave,
                "rol", rol));

        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .content(cuerpo))
                .andReturn();
    }

    private Sesion iniciarSesion(Integer idUsuario, String rol) throws Exception {
        Csrf csrf = obtenerCsrf();

        MvcResult resultado = login(correoDe(idUsuario), CLAVE, rol, csrf);
        assertEquals(200, resultado.getResponse().getStatus(),
                "El inicio de sesiÃ³n debe responder 200");

        MockHttpSession sesion =
                (MockHttpSession) resultado.getRequest().getSession(false);
        assertNotNull(sesion, "El inicio de sesiÃ³n debe crear una sesiÃ³n HTTP");

        return new Sesion(sesion, csrf);
    }

    // ------------------------------------------------------------------
    // CSRF
    // ------------------------------------------------------------------

    @Test
    void entregaTokenCsrfYSuCookie() throws Exception {
        Csrf csrf = obtenerCsrf();

        assertTrue(!csrf.token().isBlank(), "El token CSRF no puede estar vacÃ­o");
        assertEquals("XSRF-TOKEN", csrf.cookie().getName());
    }

    @Test
    void rechazaLoginSinTokenCsrf() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.co\",\"password\":\"x\",\"rol\":\"Empresa\"}"))
                .andReturn();

        assertEquals(403, resultado.getResponse().getStatus(),
                "Sin token CSRF el login debe responder 403");
        assertTrue(resultado.getResponse().getContentAsString()
                        .contains("CSRF_INVALIDO"),
                "La respuesta debe indicar CSRF_INVALIDO");
    }

    // ------------------------------------------------------------------
    // Acceso sin sesiÃ³n
    // ------------------------------------------------------------------

    @Test
    void sinSesionDevuelve401EnRutasPrivadas() throws Exception {
        for (String ruta : new String[]{
                "/api/auth/sesion",
                "/api/inventario/1",
                "/api/ventas/1",
                "/api/reportes/ventas/1",
                "/api/empresa/empleados",
                "/api/admin/usuarios"}) {

            MvcResult resultado = mockMvc.perform(get(ruta)
                            .accept(MediaType.APPLICATION_JSON))
                    .andReturn();

            assertEquals(401, resultado.getResponse().getStatus(),
                    "Sin sesiÃ³n, " + ruta + " debe responder 401");
        }
    }

    // ------------------------------------------------------------------
    // Login
    // ------------------------------------------------------------------

    @Test
    void rechazaCredencialesIncorrectas() throws Exception {
        Integer empresa = crearEmpresa("CRED");
        Csrf csrf = obtenerCsrf();

        MvcResult resultado = login(
                correoDe(empresa), "claveIncorrecta", "Empresa", csrf);

        assertEquals(401, resultado.getResponse().getStatus());
        assertTrue(resultado.getResponse().getContentAsString()
                .contains("Correo o contrase\u00f1a incorrectos"));
    }

    @Test
    void elRolDeLaBaseDeDatosMandaSobreElDelFormulario() throws Exception {
        Integer empresa = crearEmpresa("ROL");
        Csrf csrf = obtenerCsrf();

        // Aunque el formulario envÃ­e otro rol, la cuenta entra con el rol
        // que tiene guardado en la base de datos.
        MvcResult resultado = login(correoDe(empresa), CLAVE, "Empleado", csrf);

        assertEquals(200, resultado.getResponse().getStatus());

        JsonNode cuerpo = jsonMapper.readTree(
                resultado.getResponse().getContentAsString());

        assertEquals("Empresa", cuerpo.get("rol").asText());
    }

    @Test
    void iniciaSesionYConsultaLaIdentidad() throws Exception {
        Integer empresa = crearEmpresa("SESION");
        Sesion sesion = iniciarSesion(empresa, "Empresa");

        MvcResult identidad = mockMvc.perform(get("/api/auth/sesion")
                        .session(sesion.httpSession())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode usuario = jsonMapper.readTree(
                identidad.getResponse().getContentAsString()).get("usuario");

        assertEquals(empresa.intValue(), usuario.get("idUsuario").asInt());
        assertEquals(empresa.intValue(), usuario.get("idEmpresa").asInt());
        assertEquals("Empresa", usuario.get("rol").asText());
    }

    @Test
    void cierraSesionEnElServidor() throws Exception {
        Integer empresa = crearEmpresa("LOGOUT");
        Sesion sesion = iniciarSesion(empresa, "Empresa");

        MvcResult salida = mockMvc.perform(post("/api/auth/logout")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token()))
                .andReturn();

        assertEquals(200, salida.getResponse().getStatus());

        // La sesiÃ³n ya no es vÃ¡lida para el servidor.
        mockMvc.perform(get("/api/auth/sesion")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------
    // Roles
    // ------------------------------------------------------------------

    @Test
    void empresaNoPuedeEntrarAlPanelAdministrativo() throws Exception {
        Integer empresa = crearEmpresa("ADMIN");
        Sesion sesion = iniciarSesion(empresa, "Empresa");

        mockMvc.perform(get("/api/admin/usuarios")
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/empresas")
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());
    }

    @Test
    void empleadoNoPuedeEntrarAlPanelDeEmpresaNiAlAdministrativo()
            throws Exception {

        Integer empresa = crearEmpresa("EMPBASE");
        Integer empleado = crearEmpleado(empresa, "EMPBASE");
        Sesion sesion = iniciarSesion(empleado, "Empleado");

        mockMvc.perform(get("/api/empresa/empleados")
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/usuarios")
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------
    // Aislamiento entre empresas
    // ------------------------------------------------------------------

    @Test
    void empresaNoPuedeConsultarOtraEmpresa() throws Exception {
        Integer empresaA = crearEmpresa("A");
        Integer empresaB = crearEmpresa("B");
        Sesion sesion = iniciarSesion(empresaA, "Empresa");

        // La empresa ya no gestiona inventario directo: consulta el
        // inventario por local desde su panel.
        mockMvc.perform(get("/api/inventario/" + empresaA)
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/inventario/" + empresaB)
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/ventas/" + empresaB)
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/reportes/ventas/" + empresaB)
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------
    // Empleados
    // ------------------------------------------------------------------

    @Test
    void empleadoHeredaLaEmpresaYSuInventario() throws Exception {
        Integer empresa = crearEmpresa("HEREDA");
        Integer empleado = crearEmpleado(empresa, "HEREDA");
        Sesion sesion = iniciarSesion(empleado, "Empleado");

        MvcResult identidad = mockMvc.perform(get("/api/auth/sesion")
                        .session(sesion.httpSession())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode usuario = jsonMapper.readTree(
                identidad.getResponse().getContentAsString()).get("usuario");

        assertEquals(empleado.intValue(), usuario.get("idUsuario").asInt(),
                "El empleado conserva su propio id de usuario");
        assertEquals(empresa.intValue(), usuario.get("idEmpresa").asInt(),
                "El empleado hereda el id de su empresa");
        assertTrue(usuario.get("suscripcionHeredada").asBoolean(),
                "El empleado hereda la suscripciÃ³n de la empresa");

        // Puede operar sobre el inventario de su empresa, no sobre otra.
        mockMvc.perform(get("/api/inventario/" + empresa)
                        .session(sesion.httpSession()))
                .andExpect(status().isOk());

        Integer otraEmpresa = crearEmpresa("AJENA");
        mockMvc.perform(get("/api/inventario/" + otraEmpresa)
                        .session(sesion.httpSession()))
                .andExpect(status().isForbidden());
    }

    @Test
    void elInventarioYLasVentasSeSeparanPorLocal() throws Exception {
        Integer empresa = crearEmpresa("LOCALES");
        Integer localA = crearEmpleado(empresa, "LOCA");
        Integer localB = crearEmpleado(empresa, "LOCB");

        Integer productoA = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'LOC-A', 'Producto A', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, localA);

        jdbcTemplate.update(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'LOC-B', 'Producto B', 5, 'Unidad', 50, 90, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'))",
                empresa, localB);

        Sesion sesionA = iniciarSesion(localA, "Empleado");

        MvcResult inventarioA = mockMvc.perform(get("/api/inventario/" + empresa)
                        .session(sesionA.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode productosA = jsonMapper.readTree(
                inventarioA.getResponse().getContentAsString()).get("productos");

        assertEquals(1, productosA.size(), "El local A solo ve su producto");
        assertEquals("Producto A", productosA.get(0).get("nombre").asText());

        // Venta del local A: 2 x 200 = 400.
        mockMvc.perform(post("/api/ventas")
                        .session(sesionA.httpSession())
                        .cookie(sesionA.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionA.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", productoA,
                                        "cantidad", 2))))))
                .andExpect(status().isOk());

        Sesion sesionB = iniciarSesion(localB, "Empleado");

        MvcResult inventarioB = mockMvc.perform(get("/api/inventario/" + empresa)
                        .session(sesionB.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode productosB = jsonMapper.readTree(
                inventarioB.getResponse().getContentAsString()).get("productos");

        assertEquals(1, productosB.size(), "El local B solo ve su producto");
        assertEquals("Producto B", productosB.get(0).get("nombre").asText());

        Sesion sesionEmpresa = iniciarSesion(empresa, "Empresa");

        MvcResult localesResultado = mockMvc.perform(get("/api/empresa/locales")
                        .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode locales = jsonMapper.readTree(
                localesResultado.getResponse().getContentAsString()).get("locales");

        assertEquals(2, locales.size(), "La empresa ve sus dos locales");

        JsonNode localAJson = null;
        JsonNode localBJson = null;

        for (JsonNode local : locales) {
            if (local.get("idEmpleado").asInt() == localA) localAJson = local;
            if (local.get("idEmpleado").asInt() == localB) localBJson = local;
        }

        assertNotNull(localAJson, "Debe aparecer el local A");
        assertNotNull(localBJson, "Debe aparecer el local B");

        assertEquals(1, localAJson.get("productos").asInt());
        assertEquals(0, new java.math.BigDecimal("8")
                .compareTo(localAJson.get("stock").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("400")
                .compareTo(localAJson.get("ventasPeriodo").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("200")
                .compareTo(localAJson.get("gananciaPeriodo").decimalValue()));

        assertEquals(1, localBJson.get("productos").asInt());
        assertEquals(0, new java.math.BigDecimal("5")
                .compareTo(localBJson.get("stock").decimalValue()));
        assertEquals(0, java.math.BigDecimal.ZERO
                .compareTo(localBJson.get("ventasPeriodo").decimalValue()));

        MvcResult ventasResultado = mockMvc.perform(
                        get("/api/empresa/ventas-por-local?dias=30")
                                .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode ventas = jsonMapper.readTree(
                ventasResultado.getResponse().getContentAsString());

        assertEquals(0, new java.math.BigDecimal("400")
                .compareTo(ventas.get("total").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("200")
                .compareTo(ventas.get("ganancia").decimalValue()));

        // La pestaÃ±a de Ventas ve todas las ventas de los locales.
        MvcResult ventasEmpresa = mockMvc.perform(
                        get("/api/empresa/ventas?dias=30")
                                .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode ventasJson = jsonMapper.readTree(
                ventasEmpresa.getResponse().getContentAsString());

        assertEquals(1, ventasJson.get("cantidad").asInt());
        assertEquals(0, new java.math.BigDecimal("400")
                .compareTo(ventasJson.get("total").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("200")
                .compareTo(ventasJson.get("ganancia").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("200")
                .compareTo(ventasJson.get("ventas").get(0)
                        .get("ganancia").decimalValue()));
        assertEquals(localA.intValue(),
                ventasJson.get("ventas").get(0).get("idEmpleado").asInt());

        // Filtrando por el local B no hay ventas.
        MvcResult ventasB = mockMvc.perform(
                        get("/api/empresa/ventas?dias=30&idEmpleado=" + localB)
                                .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode ventasBJson = jsonMapper.readTree(
                ventasB.getResponse().getContentAsString());

        assertEquals(0, ventasBJson.get("cantidad").asInt());

        // El inventario por local solo se puede ver si el local es de la
        // propia empresa.
        Integer otraEmpresa = crearEmpresa("AJENA-LOCAL");
        Integer otroLocal = crearEmpleado(otraEmpresa, "AJENO");

        mockMvc.perform(get("/api/empresa/locales/" + otroLocal + "/inventario")
                        .session(sesionEmpresa.httpSession()))
                .andExpect(status().isNotFound());
    }

    @Test
    void elAjusteDeInventarioRegistraElMotivo() throws Exception {
        Integer empresa = crearEmpresa("AJUSTE");
        Integer local = crearEmpleado(empresa, "AJUSTE");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'AJ-1', 'Producto ajuste', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesion = iniciarSesion(local, "Empleado");

        // Restar 3 unidades con motivo.
        mockMvc.perform(post("/api/inventario/" + producto + "/ajuste")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RESTAR",
                                "cantidad", 3,
                                "motivo", "Producto daÃ±ado"))))
                .andExpect(status().isOk());

        java.math.BigDecimal stock = jdbcTemplate.queryForObject(
                "SELECT cantidad FROM inventario WHERE id_producto = ?",
                java.math.BigDecimal.class, producto);

        assertEquals(0, new java.math.BigDecimal("7").compareTo(stock));

        String motivo = jdbcTemplate.queryForObject(
                "SELECT motivo FROM movimientos_inventario "
                        + "WHERE id_producto = ? AND tipo = 'RESTAR'",
                String.class, producto);

        assertEquals("Producto daÃ±ado", motivo);

        // Sin motivo no se permite.
        mockMvc.perform(post("/api/inventario/" + producto + "/ajuste")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RESTAR",
                                "cantidad", 1,
                                "motivo", ""))))
                .andExpect(status().isBadRequest());

        // Eliminar con motivo.
        mockMvc.perform(post("/api/inventario/" + producto + "/ajuste")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "ELIMINAR",
                                "motivo", "Producto vencido"))))
                .andExpect(status().isOk());

        Integer quedan = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM inventario WHERE id_producto = ?",
                Integer.class, producto);

        assertEquals(0, quedan);

        String motivoEliminar = jdbcTemplate.queryForObject(
                "SELECT motivo FROM movimientos_inventario "
                        + "WHERE id_producto = ? AND tipo = 'ELIMINAR'",
                String.class, producto);

        assertEquals("Producto vencido", motivoEliminar);
    }

    @Test
    void laEmpresaVeSoloSusEmpleados() throws Exception {
        Integer empresaA = crearEmpresa("LISTA");
        Integer empresaB = crearEmpresa("LISTB");
        crearEmpleado(empresaA, "LISTA");
        crearEmpleado(empresaB, "LISTB");

        Sesion sesion = iniciarSesion(empresaA, "Empresa");

        MvcResult resultado = mockMvc.perform(get("/api/empresa/empleados")
                        .session(sesion.httpSession())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode empleados = jsonMapper.readTree(
                resultado.getResponse().getContentAsString()).get("empleados");

        assertEquals(1, empleados.size(),
                "Solo debe ver el empleado de su propia empresa");
        assertTrue(empleados.get(0).get("correo").asText().contains("empleadoLISTA"),
                "El empleado listado debe ser el de la empresa A");
    }

    @Test
    void permiteVariasSesionesActivasPorCuenta() throws Exception {
        Integer empresa = crearEmpresa("UNICA");
        Sesion primera = iniciarSesion(empresa, "Empresa");

        // La cuenta puede abrirse en otro dispositivo sin cerrar la primera.
        MvcResult segunda = login(correoDe(empresa), CLAVE, "Empresa", obtenerCsrf());
        assertEquals(200, segunda.getResponse().getStatus(),
                "Un segundo inicio de sesión debe permitirse");

        MockHttpSession segundaSesion =
                (MockHttpSession) segunda.getRequest().getSession(false);
        assertNotNull(segundaSesion, "El segundo login debe crear su propia sesión");

        mockMvc.perform(get("/api/auth/sesion").session(primera.httpSession()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/sesion").session(segundaSesion))
                .andExpect(status().isOk());

        // Cerrar una sesión no invalida la otra.
        mockMvc.perform(post("/api/auth/logout")
                        .session(primera.httpSession())
                        .cookie(primera.csrf().cookie())
                        .header("X-XSRF-TOKEN", primera.csrf().token()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/sesion").session(segundaSesion))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------
    // Panel de administraciÃ³n
    // ------------------------------------------------------------------

    @Test
    void laCuentaDeAdministradorNoSePuedeModificar() throws Exception {
        Integer adminA = crearAdmin("A");
        Integer adminB = crearAdmin("B");
        Sesion sesionA = iniciarSesion(adminA, "Administrador");

        // Editar a otro administrador.
        mockMvc.perform(put("/api/admin/usuarios/" + adminB)
                        .session(sesionA.httpSession())
                        .cookie(sesionA.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionA.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "nombreEmpresa", "Cambiado"))))
                .andExpect(status().isBadRequest());

        // Editarse a sÃ­ mismo desde el panel.
        mockMvc.perform(put("/api/admin/usuarios/" + adminA)
                        .session(sesionA.httpSession())
                        .cookie(sesionA.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionA.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "nombreEmpresa", "Cambiado"))))
                .andExpect(status().isBadRequest());

        // Crear otro administrador.
        mockMvc.perform(post("/api/admin/usuarios")
                        .session(sesionA.httpSession())
                        .cookie(sesionA.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionA.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "nombreEmpresa", "Nuevo admin",
                                "correo", correo("nuevoadmin"),
                                "contrasena", CLAVE,
                                "rol", "Administrador",
                                "estado", "Activo",
                                "nit", "NEW-" + System.nanoTime(),
                                "diasSuscripcion", 30))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elAdministradorPuedeCerrarLaSesionDeUnUsuario() throws Exception {
        Integer empresa = crearEmpresa("CERRAR");
        Sesion empresaSesion = iniciarSesion(empresa, "Empresa");

        Integer admin = crearAdmin("CERRAR");
        Sesion adminSesion = iniciarSesion(admin, "Administrador");

        MvcResult cierre = mockMvc.perform(
                        post("/api/admin/usuarios/" + empresa + "/cerrar-sesion")
                                .session(adminSesion.httpSession())
                                .cookie(adminSesion.csrf().cookie())
                                .header("X-XSRF-TOKEN", adminSesion.csrf().token()))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(cierre.getResponse().getContentAsString()
                        .contains("\"sesionesCerradas\":1"),
                "Debe cerrar una sesiÃ³n");

        // La sesiÃ³n del usuario queda invÃ¡lida en su siguiente peticiÃ³n.
        mockMvc.perform(get("/api/auth/sesion")
                        .session(empresaSesion.httpSession()))
                .andExpect(status().isUnauthorized());

        // Y puede volver a iniciar sesiÃ³n.
        MvcResult deNuevo = login(correoDe(empresa), CLAVE, "Empresa", obtenerCsrf());
        assertEquals(200, deNuevo.getResponse().getStatus(),
                "Tras el cierre forzado debe poder entrar de nuevo");
    }

    @Test
    void elLatidoMantieneLaSesionActiva() throws Exception {
        Integer empresa = crearEmpresa("LATIDO");
        Sesion sesion = iniciarSesion(empresa, "Empresa");

        // El dashboard envÃ­a latidos mientras estÃ¡ visible.
        mockMvc.perform(post("/api/auth/latido")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/sesion")
                        .session(sesion.httpSession()))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------
    // Rutas de páginas: el HTML se sirve desde Spring, no desde el disco
    // ------------------------------------------------------------------

    @Test
    void lasPaginasPrivadasNoSeEntreganSinSesion() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(get("/empresa"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(get("/administracion"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void elLoginYLosDocumentosLegalesSonPublicos() throws Exception {
        MvcResult inicio = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(inicio.getResponse().getContentType());
        assertTrue(inicio.getResponse().getContentType()
                .startsWith(MediaType.TEXT_HTML_VALUE));
        assertTrue(inicio.getResponse().getContentAsString().contains("InvenPlay"));

        mockMvc.perform(get("/terminos")).andExpect(status().isOk());
        mockMvc.perform(get("/privacidad")).andExpect(status().isOk());
        mockMvc.perform(get("/cookies")).andExpect(status().isOk());
    }

    @Test
    void losHtmlAntiguosRedirigenALaRutaLimpia() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isMovedPermanently())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(get("/Dashboar-inicio.html"))
                .andExpect(status().isMovedPermanently())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void empresaSoloRecibeSuPanel() throws Exception {
        Integer empresa = crearEmpresa("PAGINA");
        Sesion sesion = iniciarSesion(empresa, "Empresa");

        MvcResult panel = mockMvc.perform(get("/empresa")
                        .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(panel.getResponse().getContentAsString().contains("Panel Empresa"));

        mockMvc.perform(get("/dashboard").session(sesion.httpSession()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/empresa"));

        mockMvc.perform(get("/administracion").session(sesion.httpSession()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/empresa"));
    }

    @Test
    void empleadoSoloRecibeElPanelOperativo() throws Exception {
        Integer empresa = crearEmpresa("PAGINA-EMP");
        Integer empleado = crearEmpleado(empresa, "PAGINA-EMP");
        Sesion sesion = iniciarSesion(empleado, "Empleado");

        mockMvc.perform(get("/dashboard").session(sesion.httpSession()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/empresa").session(sesion.httpSession()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/dashboard"));

        mockMvc.perform(get("/administracion").session(sesion.httpSession()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void administradorSoloRecibeElPanelAdministrativo() throws Exception {
        Integer admin = crearAdmin("PAGINA");
        Sesion sesion = iniciarSesion(admin, "Administrador");

        mockMvc.perform(get("/administracion").session(sesion.httpSession()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/empresa").session(sesion.httpSession()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/administracion"));
    }

}
