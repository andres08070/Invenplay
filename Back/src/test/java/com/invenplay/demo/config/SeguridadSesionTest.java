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
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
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

    private Integer crearVendedor(Integer idEmpresa, Integer idEmpleado,
                                  String sufijo) {
        jdbcTemplate.update(
                "INSERT INTO roles (nombre, descripcion) VALUES ('Vendedor', "
                        + "'Registra ventas y consulta reportes; no gestiona inventario') "
                        + "ON CONFLICT (nombre) DO NOTHING");

        return jdbcTemplate.queryForObject(
                "INSERT INTO usuarios (nombre_empresa, nit, correo, contrasena, id_rol, "
                        + "id_estado, id_empresa, id_empleado) VALUES (?, NULL, ?, ?, "
                        + "(SELECT id_rol FROM roles WHERE nombre = 'Vendedor'), "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'), ?, ?) "
                        + "RETURNING id_usuario",
                Integer.class,
                "Vendedor prueba " + sufijo,
                correo("vendedor" + sufijo),
                contrasenaServicio.hashear(CLAVE),
                idEmpresa,
                idEmpleado);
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
                .andExpect(redirectedUrl("/inicio"));

        mockMvc.perform(get("/empresa"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/inicio"));

        mockMvc.perform(get("/administracion"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/inicio"));
    }

    @Test
    void elInicioElLoginYLosDocumentosLegalesSonPublicos() throws Exception {
        MvcResult portada = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(portada.getResponse().getContentType());
        assertTrue(portada.getResponse().getContentType()
                .startsWith(MediaType.TEXT_HTML_VALUE));
        assertTrue(portada.getResponse().getContentAsString().contains("InvenPlay"));

        MvcResult login = mockMvc.perform(get("/inicio"))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(login.getResponse().getContentType());
        assertTrue(login.getResponse().getContentType()
                .startsWith(MediaType.TEXT_HTML_VALUE));
        assertTrue(login.getResponse().getContentAsString()
                .contains("id=\"loginForm\""));

        mockMvc.perform(get("/terminos")).andExpect(status().isOk());
        mockMvc.perform(get("/privacidad")).andExpect(status().isOk());
        mockMvc.perform(get("/cookies")).andExpect(status().isOk());
    }

    @Test
    void losPlanesDeLaPortadaSeConsultanSinSesion() throws Exception {
        MvcResult resultado = mockMvc.perform(get("/api/planes"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode cuerpo = jsonMapper.readTree(
                resultado.getResponse().getContentAsString());

        assertTrue(cuerpo.path("success").asBoolean(),
                "La respuesta debe indicar success");
        assertTrue(cuerpo.path("planes").isArray(),
                "Los planes deben llegar como arreglo");
    }

    @Test
    void losHtmlAntiguosRedirigenALaRutaLimpia() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isMovedPermanently())
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(get("/Inicio.html"))
                .andExpect(status().isMovedPermanently())
                .andExpect(redirectedUrl("/inicio"));

        mockMvc.perform(get("/inicio.html"))
                .andExpect(status().isMovedPermanently())
                .andExpect(redirectedUrl("/inicio"));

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

    // ------------------------------------------------------------------
    // Rol Vendedor: hereda la empresa del empleado, solo vende y reporta
    // ------------------------------------------------------------------

    @Test
    void vendedorHeredaLaEmpresaYVeElInventarioDeSuEmpleado() throws Exception {
        Integer empresa = crearEmpresa("VENDE");
        Integer localA = crearEmpleado(empresa, "VENDE-A");
        Integer localB = crearEmpleado(empresa, "VENDE-B");
        Integer vendedor = crearVendedor(empresa, localA, "VENDE");

        jdbcTemplate.update(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'VEN-A', 'Producto A', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'))",
                empresa, localA);

        jdbcTemplate.update(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'VEN-B', 'Producto B', 5, 'Unidad', 50, 90, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo'))",
                empresa, localB);

        Sesion sesion = iniciarSesion(vendedor, "Vendedor");

        MvcResult identidad = mockMvc.perform(get("/api/auth/sesion")
                        .session(sesion.httpSession())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode usuario = jsonMapper.readTree(
                identidad.getResponse().getContentAsString()).get("usuario");

        assertEquals("Vendedor", usuario.get("rol").asText());
        assertEquals(empresa.intValue(), usuario.get("idEmpresa").asInt(),
                "El vendedor hereda el id de su empresa");
        assertEquals(localA.intValue(), usuario.get("idEmpleado").asInt(),
                "El vendedor depende del empleado indicado");
        assertTrue(usuario.get("suscripcionHeredada").asBoolean(),
                "El vendedor hereda la suscripción de la empresa");

        // Puede entrar al panel operativo, no al de empresa.
        mockMvc.perform(get("/dashboard").session(sesion.httpSession()))
                .andExpect(status().isOk());

        // Ve solo el inventario del empleado del que depende.
        MvcResult inventario = mockMvc.perform(get("/api/inventario/" + empresa)
                        .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode productos = jsonMapper.readTree(
                inventario.getResponse().getContentAsString()).get("productos");

        assertEquals(1, productos.size(),
                "El vendedor ve solo el inventario de su empleado");
        assertEquals("Producto A", productos.get(0).get("nombre").asText());
    }

    @Test
    void vendedorNoPuedeRegistrarNiAjustarInventario() throws Exception {
        Integer empresa = crearEmpresa("VENDENO");
        Integer local = crearEmpleado(empresa, "VENDENO");
        Integer vendedor = crearVendedor(empresa, local, "VENDENO");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'VNO-1', 'Producto vendedor', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesion = iniciarSesion(vendedor, "Vendedor");

        // Registrar o reponer un producto.
        mockMvc.perform(post("/api/inventario")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "nombre", "Producto nuevo",
                                "cantidad", 1,
                                "unidadMedida", "Unidad"))))
                .andExpect(status().isForbidden());

        // Restar o eliminar un producto.
        mockMvc.perform(post("/api/inventario/" + producto + "/ajuste")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "ELIMINAR",
                                "motivo", "Sin permisos"))))
                .andExpect(status().isForbidden());

        // El producto sigue intacto.
        Integer existe = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM inventario WHERE id_producto = ?",
                Integer.class, producto);
        assertEquals(1, existe);
    }

    @Test
    void vendedorPuedeVenderLosProductosDeSuEmpleado() throws Exception {
        Integer empresa = crearEmpresa("VENTA");
        Integer local = crearEmpleado(empresa, "VENTA");
        Integer vendedor = crearVendedor(empresa, local, "VENTA");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'VT-1', 'Producto vendible', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesion = iniciarSesion(vendedor, "Vendedor");

        // Vende un producto del local de su empleado.
        mockMvc.perform(post("/api/ventas")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 2))))))
                .andExpect(status().isOk());

        java.math.BigDecimal stock = jdbcTemplate.queryForObject(
                "SELECT cantidad FROM inventario WHERE id_producto = ?",
                java.math.BigDecimal.class, producto);
        assertEquals(0, new java.math.BigDecimal("8").compareTo(stock),
                "La venta descuenta el stock del local");

        Integer localGuardado = jdbcTemplate.queryForObject(
                "SELECT id_empleado FROM ventas WHERE id_usuario = ? "
                        + "ORDER BY id_venta DESC LIMIT 1",
                Integer.class, empresa);
        assertEquals(local, localGuardado,
                "La venta queda dentro del local del empleado");

        Integer vendedorGuardado = jdbcTemplate.queryForObject(
                "SELECT id_vendedor FROM ventas WHERE id_usuario = ? "
                        + "ORDER BY id_venta DESC LIMIT 1",
                Integer.class, empresa);
        assertEquals(vendedor, vendedorGuardado,
                "La venta queda a nombre del vendedor que la registró");

        // El reporte del vendedor solo cuenta sus propias ventas.
        MvcResult reporte = mockMvc.perform(
                        get("/api/reportes/ventas/" + empresa + "?dias=30")
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode datos = jsonMapper.readTree(
                reporte.getResponse().getContentAsString()).get("reporte");

        assertEquals(0, new java.math.BigDecimal("400")
                .compareTo(datos.get("resumen").get("ingresosPeriodo").decimalValue()));
        assertEquals(1, datos.get("resumen").get("ventasPeriodo").asInt());

        MvcResult excel = mockMvc.perform(
                        get("/api/reportes/ventas/" + empresa + "/excel?dias=30")
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excel.getResponse().getContentType());

        byte[] excelBytes = excel.getResponse().getContentAsByteArray();
        assertTrue(excelBytes.length > 1000);
        assertEquals('P', (char) excelBytes[0]);
        assertEquals('K', (char) excelBytes[1]);

        // El empleado ve la venta de su vendedor dentro de su local.
        Sesion sesionEmpleado = iniciarSesion(local, "Empleado");

        MvcResult ventasEmpleado = mockMvc.perform(
                        get("/api/ventas/" + empresa)
                                .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode ventasJson = jsonMapper.readTree(
                ventasEmpleado.getResponse().getContentAsString());

        assertEquals(1, ventasJson.get("ventas").size(),
                "El empleado ve la venta de su vendedor");
        assertEquals(0, new java.math.BigDecimal("400").compareTo(
                ventasJson.get("resumen").get("ingresosHoy").decimalValue()));

        // La empresa también la ve y la suma dentro del local.
        Sesion sesionEmpresa = iniciarSesion(empresa, "Empresa");

        MvcResult porLocal = mockMvc.perform(
                        get("/api/empresa/ventas-por-local?dias=30")
                                .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode locales = jsonMapper.readTree(
                porLocal.getResponse().getContentAsString());

        assertEquals(0, new java.math.BigDecimal("400")
                .compareTo(locales.get("total").decimalValue()));
    }

    @Test
    void vendedorNoPuedeVenderProductosDeOtroLocal() throws Exception {
        Integer empresa = crearEmpresa("OTRO");
        Integer localPropio = crearEmpleado(empresa, "OTRO-A");
        Integer localAjeno = crearEmpleado(empresa, "OTRO-B");
        Integer vendedor = crearVendedor(empresa, localPropio, "OTRO");

        Integer productoAjeno = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'OTRO-1', 'Producto ajeno', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, localAjeno);

        Sesion sesion = iniciarSesion(vendedor, "Vendedor");

        mockMvc.perform(post("/api/ventas")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", productoAjeno,
                                        "cantidad", 1))))))
                .andExpect(status().isBadRequest());

        java.math.BigDecimal stock = jdbcTemplate.queryForObject(
                "SELECT cantidad FROM inventario WHERE id_producto = ?",
                java.math.BigDecimal.class, productoAjeno);
        assertEquals(0, new java.math.BigDecimal("10").compareTo(stock),
                "El stock del otro local no cambia");
    }

    @Test
    void ventaEnEfectivoEntraALaCajaFisica() throws Exception {
        Integer empresa = crearEmpresa("CAJAEF");
        Integer local = crearEmpleado(empresa, "CAJAEF");
        Integer vendedor = crearVendedor(empresa, local, "CAJAEF");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'CE-1', 'Producto caja', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesionVendedor = iniciarSesion(vendedor, "Vendedor");

        mockMvc.perform(post("/api/ventas")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "EFECTIVO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 2))))))
                .andExpect(status().isOk());

        // Otra venta pagada por transferencia entra a la caja digital.
        mockMvc.perform(post("/api/ventas")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "DIGITAL",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 1))))))
                .andExpect(status().isOk());

        Sesion sesionEmpleado = iniciarSesion(local, "Empleado");

        MvcResult resultado = mockMvc.perform(get("/api/caja/" + empresa)
                        .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode caja = jsonMapper.readTree(
                resultado.getResponse().getContentAsString()).get("caja");

        assertEquals(0, new java.math.BigDecimal("400")
                .compareTo(caja.get("resumen").get("fisico").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("200")
                .compareTo(caja.get("resumen").get("digital").decimalValue()));
        assertEquals(2, caja.get("movimientos").size());

        boolean hayFisico = false;
        boolean hayDigital = false;

        for (JsonNode movimiento : caja.get("movimientos")) {
            if ("FISICO".equals(movimiento.get("medio").asText())) hayFisico = true;
            if ("DIGITAL".equals(movimiento.get("medio").asText())) hayDigital = true;
            assertEquals("VENTA", movimiento.get("tipo").asText());
        }

        assertTrue(hayFisico && hayDigital,
                "Debe haber un movimiento físico y uno digital");
    }

    @Test
    void noSePuedeRetirarMasDeLoQueHayEnLaCaja() throws Exception {
        Integer empresa = crearEmpresa("RETIRO");
        Integer local = crearEmpleado(empresa, "RETIRO");
        Sesion sesion = iniciarSesion(local, "Empleado");

        // Se cargan 400 físicos y 200 digitales.
        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "INGRESO",
                                "medio", "FISICO",
                                "monto", 400,
                                "descripcion", "Base física"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "INGRESO",
                                "medio", "DIGITAL",
                                "monto", 200,
                                "descripcion", "Base digital"))))
                .andExpect(status().isOk());

        // No se puede sacar más de cada medio.
        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RETIRO",
                                "medio", "FISICO",
                                "monto", 500,
                                "descripcion", "Retiro excesivo"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RETIRO",
                                "medio", "DIGITAL",
                                "monto", 300,
                                "descripcion", "Retiro excesivo"))))
                .andExpect(status().isBadRequest());

        // Sí se puede retirar exactamente lo disponible.
        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RETIRO",
                                "medio", "FISICO",
                                "monto", 400,
                                "descripcion", "Retiro total físico"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RETIRO",
                                "medio", "DIGITAL",
                                "monto", 200,
                                "descripcion", "Retiro total digital"))))
                .andExpect(status().isOk());

        // Ya sin saldo, cualquier retiro se rechaza.
        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "RETIRO",
                                "medio", "FISICO",
                                "monto", 1,
                                "descripcion", "Sin saldo"))))
                .andExpect(status().isBadRequest());

        MvcResult resultado = mockMvc.perform(get("/api/caja/" + empresa)
                        .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode resumen = jsonMapper.readTree(
                resultado.getResponse().getContentAsString())
                .get("caja").get("resumen");

        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(
                resumen.get("fisico").decimalValue()));
        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(
                resumen.get("digital").decimalValue()));
    }

    @Test
    void elReporteDiarioSeGeneraEnPdfYExcel() throws Exception {
        Integer empresa = crearEmpresa("DIARIO");
        Integer local = crearEmpleado(empresa, "DIARIO");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'DIA-1', 'Producto diario', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesion = iniciarSesion(local, "Empleado");

        mockMvc.perform(post("/api/ventas")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "EFECTIVO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 2))))))
                .andExpect(status().isOk());

        String fecha = java.time.LocalDate.now().toString();

        MvcResult pdf = mockMvc.perform(
                        get("/api/reportes/ventas/" + empresa
                                + "/diario/pdf?fecha=" + fecha)
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(pdf.getResponse().getContentType()
                .startsWith(MediaType.APPLICATION_PDF_VALUE));

        byte[] bytes = pdf.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 1000);

        try (PDDocument documento = Loader.loadPDF(bytes)) {
            String contenido = new PDFTextStripper().getText(documento);
            assertTrue(contenido.contains("Reporte diario de ventas"));
            assertTrue(contenido.contains("Producto diario"));
            assertTrue(contenido.contains("Productos vendidos"));
        }

        MvcResult excel = mockMvc.perform(
                        get("/api/reportes/ventas/" + empresa
                                + "/diario/excel?fecha=" + fecha)
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excel.getResponse().getContentType());
        assertTrue(excel.getResponse().getContentAsByteArray().length > 1000);

        String futuro = java.time.LocalDate.now().plusDays(1).toString();

        mockMvc.perform(
                        get("/api/reportes/ventas/" + empresa
                                + "/diario/pdf?fecha=" + futuro)
                                .session(sesion.httpSession()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elReciboDeUnaVentaSeDescargaEnPdf() throws Exception {
        Integer empresa = crearEmpresa("RECIBO");
        Integer local = crearEmpleado(empresa, "RECIBO");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'RC-1', 'Producto recibo', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesion = iniciarSesion(local, "Empleado");

        mockMvc.perform(post("/api/ventas")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "EFECTIVO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 1))))))
                .andExpect(status().isOk());

        Integer idVenta = jdbcTemplate.queryForObject(
                "SELECT id_venta FROM ventas WHERE id_usuario = ? "
                        + "ORDER BY id_venta DESC LIMIT 1",
                Integer.class, empresa);

        MvcResult pdf = mockMvc.perform(
                        get("/api/ventas/" + idVenta + "/recibo.pdf")
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(pdf.getResponse().getContentType());
        assertTrue(pdf.getResponse().getContentType()
                .startsWith(MediaType.APPLICATION_PDF_VALUE));

        byte[] bytes = pdf.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 1000, "El recibo PDF no debe llegar vacío");
        assertEquals('%', (char) bytes[0]);
        assertEquals('P', (char) bytes[1]);
        assertEquals('D', (char) bytes[2]);
        assertEquals('F', (char) bytes[3]);

        try (PDDocument documento = Loader.loadPDF(bytes)) {
            assertEquals(1, documento.getNumberOfPages());

            PDRectangle pagina = documento.getPage(0).getMediaBox();
            assertTrue(Math.abs(pagina.getWidth() - 226.77f) < 1f,
                    "El recibo debe medir 80 mm de ancho");
            assertTrue(pagina.getHeight() > 100f);

            String contenido = new PDFTextStripper().getText(documento);
            assertTrue(contenido.contains("RECIBO DE VENTA"));
            assertTrue(contenido.contains("Producto recibo"));
            assertTrue(contenido.contains("TOTAL"));
        }
    }

    @Test
    void cerrarCajaComparaEsperadoConContado() throws Exception {
        Integer empresa = crearEmpresa("CIERRE");
        Integer local = crearEmpleado(empresa, "CIERRE");
        Sesion sesion = iniciarSesion(local, "Empleado");

        mockMvc.perform(post("/api/caja/abrir")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "fondoFisico", 100,
                                "fondoDigital", 50))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/caja/movimiento")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "tipo", "INGRESO",
                                "medio", "FISICO",
                                "monto", 200,
                                "descripcion", "Ingreso del día"))))
                .andExpect(status().isOk());

        MvcResult cierre = mockMvc.perform(post("/api/caja/cerrar")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "contadoFisico", 280,
                                "contadoDigital", 50,
                                "notas", "Faltaron 20"))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode sesionCerrada = jsonMapper.readTree(
                cierre.getResponse().getContentAsString()).get("sesion");

        assertEquals("CERRADA", sesionCerrada.get("estado").asText());
        assertEquals(0, new java.math.BigDecimal("300").compareTo(
                sesionCerrada.get("esperadoFisico").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("-20").compareTo(
                sesionCerrada.get("diferenciaFisico").decimalValue()));
        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(
                sesionCerrada.get("diferenciaDigital").decimalValue()));

        // La caja queda cerrada y no se puede volver a cerrar.
        mockMvc.perform(post("/api/caja/cerrar")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "contadoFisico", 280,
                                "contadoDigital", 50))))
                .andExpect(status().isBadRequest());

        MvcResult caja = mockMvc.perform(get("/api/caja/" + empresa)
                        .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode detalle = jsonMapper.readTree(
                caja.getResponse().getContentAsString()).get("caja");

        assertEquals("CERRADA", detalle.get("sesion").get("estado").asText());
        assertEquals(0, new java.math.BigDecimal("280").compareTo(
                detalle.get("resumen").get("fisico").decimalValue()));
        assertEquals(1, detalle.get("ultimosCierres").size());

        MvcResult cierres = mockMvc.perform(
                        get("/api/caja/" + empresa + "/cierres?dias=30")
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode lista = jsonMapper.readTree(
                cierres.getResponse().getContentAsString()).get("cierres");

        assertEquals(1, lista.size());
        assertEquals("Faltaron 20", lista.get(0).get("notas").asText());

        MvcResult pdf = mockMvc.perform(
                        get("/api/caja/" + empresa + "/cierres/pdf?dias=30")
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(pdf.getResponse().getContentType());
        assertTrue(pdf.getResponse().getContentType()
                .startsWith(MediaType.APPLICATION_PDF_VALUE));

        byte[] bytes = pdf.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 1000);

        try (PDDocument documento = Loader.loadPDF(bytes)) {
            assertEquals(1, documento.getNumberOfPages());
            assertTrue(documento.getPage(0).getMediaBox().getWidth()
                    > documento.getPage(0).getMediaBox().getHeight());

            String contenido = new PDFTextStripper().getText(documento);
            assertTrue(contenido.contains("Reporte de cierres de caja"));
            assertTrue(contenido.contains("Faltaron 20"));
        }

        MvcResult excel = mockMvc.perform(
                        get("/api/caja/" + empresa + "/cierres/excel?dias=30")
                                .session(sesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excel.getResponse().getContentType());
        assertTrue(excel.getResponse().getContentAsByteArray().length > 1000);
    }

    @Test
    void laEmpresaConsultaLosCierresDeSusLocales() throws Exception {
        Integer empresa = crearEmpresa("CIERREEMP");
        Integer local = crearEmpleado(empresa, "CIERREEMP");
        Sesion empleado = iniciarSesion(local, "Empleado");

        mockMvc.perform(post("/api/caja/abrir")
                        .session(empleado.httpSession())
                        .cookie(empleado.csrf().cookie())
                        .header("X-XSRF-TOKEN", empleado.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "fondoFisico", 100,
                                "fondoDigital", 0))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/caja/cerrar")
                        .session(empleado.httpSession())
                        .cookie(empleado.csrf().cookie())
                        .header("X-XSRF-TOKEN", empleado.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "contadoFisico", 100,
                                "contadoDigital", 0,
                                "notas", "Cierre empresa"))))
                .andExpect(status().isOk());

        Sesion empresaSesion = iniciarSesion(empresa, "Empresa");

        MvcResult lista = mockMvc.perform(
                        get("/api/caja/" + empresa + "/cierres?dias=30")
                                .session(empresaSesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode cierres = jsonMapper.readTree(
                lista.getResponse().getContentAsString()).get("cierres");

        assertEquals(1, cierres.size());
        assertEquals("Cierre empresa", cierres.get(0).get("notas").asText());
        assertEquals(local.intValue(),
                cierres.get(0).get("idEmpleado").asInt());

        MvcResult pdf = mockMvc.perform(
                        get("/api/caja/" + empresa + "/cierres/pdf?dias=30")
                                .session(empresaSesion.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(pdf.getResponse().getContentAsByteArray().length > 1000);
    }

    @Test
    void noSePuedeCerrarUnaCajaSinAbrir() throws Exception {
        Integer empresa = crearEmpresa("SINCAJA");
        Integer local = crearEmpleado(empresa, "SINCAJA");
        Sesion sesion = iniciarSesion(local, "Empleado");

        mockMvc.perform(post("/api/caja/cerrar")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "contadoFisico", 0,
                                "contadoDigital", 0))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ventaFiadaQuedaPendienteYAlCobrarlaEntraALaCaja() throws Exception {
        Integer empresa = crearEmpresa("FIADO");
        Integer local = crearEmpleado(empresa, "FIADO");
        Integer vendedor = crearVendedor(empresa, local, "FIADO");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'FI-1', 'Producto fiado', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesionVendedor = iniciarSesion(vendedor, "Vendedor");

        mockMvc.perform(post("/api/ventas")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "FIADO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 2)),
                                "fiado", java.util.Map.of(
                                        "deudorNombre", "Cliente Fiado",
                                        "deudorTelefono", "3001234567",
                                        "nota", "Paga el viernes",
                                        "fechaVencimiento", "2026-12-31T23:59:59Z")))))
                .andExpect(status().isOk());

        Sesion sesionEmpleado = iniciarSesion(local, "Empleado");

        MvcResult fiadosResultado = mockMvc.perform(
                        get("/api/fiados/" + empresa)
                                .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode fiadosJson = jsonMapper.readTree(
                fiadosResultado.getResponse().getContentAsString());

        assertEquals(1, fiadosJson.get("resumen").get("pendientes").asInt());
        assertEquals(0, new java.math.BigDecimal("400").compareTo(
                fiadosJson.get("resumen").get("montoPendiente").decimalValue()));
        assertEquals("Cliente Fiado",
                fiadosJson.get("fiados").get(0).get("deudorNombre").asText());
        assertTrue(!fiadosJson.get("fiados").get(0)
                .get("fechaVencimiento").isNull(),
                "La fecha límite del fiado debe guardarse");

        Integer idFiado = fiadosJson.get("fiados").get(0).get("idFiado").asInt();

        // Antes de cobrar, la caja no tiene ese dinero.
        MvcResult cajaAntes = mockMvc.perform(get("/api/caja/" + empresa)
                        .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode cajaAntesJson = jsonMapper.readTree(
                cajaAntes.getResponse().getContentAsString()).get("caja");

        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(
                cajaAntesJson.get("resumen").get("fisico").decimalValue()));

        // Se cobra en físico.
        mockMvc.perform(post("/api/fiados/" + idFiado + "/pagar")
                        .session(sesionEmpleado.httpSession())
                        .cookie(sesionEmpleado.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionEmpleado.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                java.util.Map.of("medioPago", "FISICO"))))
                .andExpect(status().isOk());

        MvcResult fiadosDespues = mockMvc.perform(
                        get("/api/fiados/" + empresa)
                                .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode despues = jsonMapper.readTree(
                fiadosDespues.getResponse().getContentAsString());

        assertEquals(0, despues.get("resumen").get("pendientes").asInt());
        assertEquals(1, despues.get("resumen").get("pagados").asInt());

        MvcResult cajaDespues = mockMvc.perform(get("/api/caja/" + empresa)
                        .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode cajaDespuesJson = jsonMapper.readTree(
                cajaDespues.getResponse().getContentAsString()).get("caja");

        assertEquals(0, new java.math.BigDecimal("400").compareTo(
                cajaDespuesJson.get("resumen").get("fisico").decimalValue()));

        // La venta quedó pagada en efectivo.
        String metodo = jdbcTemplate.queryForObject(
                "SELECT metodo_pago FROM ventas WHERE id_usuario = ? "
                        + "ORDER BY id_venta DESC LIMIT 1",
                String.class, empresa);
        assertEquals("EFECTIVO", metodo);
    }

    @Test
    void abonoParcialDejaSaldoYCompletaElFiado() throws Exception {
        Integer empresa = crearEmpresa("ABONO");
        Integer local = crearEmpleado(empresa, "ABONO");
        Integer vendedor = crearVendedor(empresa, local, "ABONO");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'AB-1', 'Producto abono', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesionVendedor = iniciarSesion(vendedor, "Vendedor");

        mockMvc.perform(post("/api/ventas")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "FIADO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 2)),
                                "fiado", java.util.Map.of(
                                        "deudorNombre", "Cliente Abono")))))
                .andExpect(status().isOk());

        Integer idFiado = jdbcTemplate.queryForObject(
                "SELECT id_fiado FROM fiados WHERE id_usuario = ? "
                        + "ORDER BY id_fiado DESC LIMIT 1",
                Integer.class, empresa);

        Sesion sesionEmpleado = iniciarSesion(local, "Empleado");

        // Primer abono: quedan 250 pendientes.
        mockMvc.perform(post("/api/fiados/" + idFiado + "/pagar")
                        .session(sesionEmpleado.httpSession())
                        .cookie(sesionEmpleado.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionEmpleado.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "medioPago", "FISICO",
                                "monto", 150))))
                .andExpect(status().isOk());

        MvcResult parcial = mockMvc.perform(
                        get("/api/fiados/" + empresa)
                                .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode fiadoParcial = jsonMapper.readTree(
                parcial.getResponse().getContentAsString()).get("fiados").get(0);

        assertEquals("PENDIENTE", fiadoParcial.get("estado").asText());
        assertEquals(0, new java.math.BigDecimal("150").compareTo(
                fiadoParcial.get("montoPagado").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("250").compareTo(
                fiadoParcial.get("saldo").decimalValue()));

        // No se puede cobrar más que el saldo.
        mockMvc.perform(post("/api/fiados/" + idFiado + "/pagar")
                        .session(sesionEmpleado.httpSession())
                        .cookie(sesionEmpleado.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionEmpleado.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "medioPago", "FISICO",
                                "monto", 300))))
                .andExpect(status().isBadRequest());

        // Segundo abono por el saldo: queda pagado.
        mockMvc.perform(post("/api/fiados/" + idFiado + "/pagar")
                        .session(sesionEmpleado.httpSession())
                        .cookie(sesionEmpleado.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionEmpleado.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "medioPago", "DIGITAL",
                                "monto", 250))))
                .andExpect(status().isOk());

        MvcResult completo = mockMvc.perform(
                        get("/api/fiados/" + empresa)
                                .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode fiadoCompleto = jsonMapper.readTree(
                completo.getResponse().getContentAsString()).get("fiados").get(0);

        assertEquals("PAGADO", fiadoCompleto.get("estado").asText());
        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(
                fiadoCompleto.get("saldo").decimalValue()));

        // Cada abono entró a la caja en su medio.
        MvcResult caja = mockMvc.perform(get("/api/caja/" + empresa)
                        .session(sesionEmpleado.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode resumenCaja = jsonMapper.readTree(
                caja.getResponse().getContentAsString())
                .get("caja").get("resumen");

        assertEquals(0, new java.math.BigDecimal("150").compareTo(
                resumenCaja.get("fisico").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("250").compareTo(
                resumenCaja.get("digital").decimalValue()));
    }

    @Test
    void laEmpresaPuedeDescargarElReporteDeFiados() throws Exception {
        Integer empresa = crearEmpresa("FPDF");
        Integer local = crearEmpleado(empresa, "FPDF");
        Integer vendedor = crearVendedor(empresa, local, "FPDF");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'FP-1', 'Producto PDF', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesionVendedor = iniciarSesion(vendedor, "Vendedor");

        mockMvc.perform(post("/api/ventas")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "FIADO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 1)),
                                "fiado", java.util.Map.of(
                                        "deudorNombre", "Cliente PDF",
                                        "deudorDocumento", "123456789",
                                        "deudorTelefono", "3001234567",
                                        "nota", "Nota larga para validar el reporte")))))
                .andExpect(status().isOk());

        Sesion sesionEmpresa = iniciarSesion(empresa, "Empresa");

        MvcResult pdf = mockMvc.perform(
                        get("/api/fiados/" + empresa + "/pdf")
                                .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(pdf.getResponse().getContentType());
        assertTrue(pdf.getResponse().getContentType()
                .startsWith(MediaType.APPLICATION_PDF_VALUE));
        assertTrue(pdf.getResponse().getContentAsByteArray().length > 1000,
                "El PDF de fiados no debe llegar vacío");

        try (PDDocument documento = Loader.loadPDF(
                pdf.getResponse().getContentAsByteArray())) {
            assertTrue(documento.getPage(0).getMediaBox().getWidth()
                    > documento.getPage(0).getMediaBox().getHeight());

            String contenido = new PDFTextStripper().getText(documento);
            String plano = contenido.replaceAll("\\s+", " ");

            assertTrue(plano.contains("Cliente PDF"));
            assertTrue(plano.contains("123456789"));
            assertTrue(plano.contains("3001234567"));
            assertTrue(plano.contains("Nota larga para validar el reporte"));
            assertTrue(plano.contains("Saldo"));
        }

        MvcResult excel = mockMvc.perform(
                        get("/api/fiados/" + empresa + "/excel")
                                .session(sesionEmpresa.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excel.getResponse().getContentType());
        assertTrue(excel.getResponse().getContentAsByteArray().length > 1000);
    }

    @Test
    void vendedorNoPuedeCobrarUnFiado() throws Exception {
        Integer empresa = crearEmpresa("VNOPAG");
        Integer local = crearEmpleado(empresa, "VNOPAG");
        Integer vendedor = crearVendedor(empresa, local, "VNOPAG");

        Integer producto = jdbcTemplate.queryForObject(
                "INSERT INTO inventario (id_usuario, id_empleado, codigo, nombre, "
                        + "cantidad, unidad_medida, precio_compra, precio_venta, id_estado) "
                        + "VALUES (?, ?, 'VNP-1', 'Producto', 10, 'Unidad', 100, 200, "
                        + "(SELECT id_estado FROM estados WHERE nombre = 'Activo')) "
                        + "RETURNING id_producto",
                Integer.class, empresa, local);

        Sesion sesionVendedor = iniciarSesion(vendedor, "Vendedor");

        mockMvc.perform(post("/api/ventas")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "idUsuario", empresa,
                                "metodoPago", "FIADO",
                                "items", java.util.List.of(java.util.Map.of(
                                        "idProducto", producto,
                                        "cantidad", 1)),
                                "fiado", java.util.Map.of(
                                        "deudorNombre", "Cliente")))))
                .andExpect(status().isOk());

        Integer idFiado = jdbcTemplate.queryForObject(
                "SELECT id_fiado FROM fiados WHERE id_usuario = ? "
                        + "ORDER BY id_fiado DESC LIMIT 1",
                Integer.class, empresa);

        mockMvc.perform(post("/api/fiados/" + idFiado + "/pagar")
                        .session(sesionVendedor.httpSession())
                        .cookie(sesionVendedor.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesionVendedor.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(
                                java.util.Map.of("medioPago", "FISICO"))))
                .andExpect(status().isForbidden());
    }


    @Test
    void administradorNoPuedeEntrarAlDashboard() throws Exception {
        Integer admin = crearAdmin("SINDASH");
        Sesion sesion = iniciarSesion(admin, "Administrador");

        mockMvc.perform(get("/dashboard").session(sesion.httpSession()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/administracion"));
    }

    @Test
    void administradorCreaUnVendedorAsociadoAUnEmpleado() throws Exception {
        Integer admin = crearAdmin("CREAVEN");
        Integer empresa = crearEmpresa("CREAVEN");
        Integer empleado = crearEmpleado(empresa, "CREAVEN");
        Sesion sesion = iniciarSesion(admin, "Administrador");

        String correoVendedor = correo("nuevovendedor");

        MvcResult creado = mockMvc.perform(post("/api/admin/usuarios")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "nombreEmpresa", "Vendedor nuevo",
                                "correo", correoVendedor,
                                "contrasena", CLAVE,
                                "rol", "Vendedor",
                                "estado", "Activo",
                                "idEmpresa", empresa,
                                "idEmpleado", empleado,
                                "diasSuscripcion", 0))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode usuario = jsonMapper.readTree(
                creado.getResponse().getContentAsString()).get("usuario");

        assertEquals("Vendedor", usuario.get("rol").asText());
        assertEquals(empleado.intValue(), usuario.get("idEmpleado").asInt(),
                "El vendedor queda asociado al empleado");
        assertEquals(empresa.intValue(), usuario.get("idEmpresa").asInt());

        // Y puede iniciar sesión con su empleado asignado.
        Integer idVendedor = usuario.get("idUsuario").asInt();
        Sesion sesionVendedor = iniciarSesion(idVendedor, "Vendedor");

        MvcResult identidad = mockMvc.perform(get("/api/auth/sesion")
                        .session(sesionVendedor.httpSession()))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode sesionJson = jsonMapper.readTree(
                identidad.getResponse().getContentAsString()).get("usuario");

        assertEquals(empleado.intValue(), sesionJson.get("idEmpleado").asInt());
    }

    @Test
    void noSePuedeCrearUnVendedorSinEmpleado() throws Exception {
        Integer admin = crearAdmin("SINJEFE");
        Integer empresa = crearEmpresa("SINJEFE");
        Sesion sesion = iniciarSesion(admin, "Administrador");

        mockMvc.perform(post("/api/admin/usuarios")
                        .session(sesion.httpSession())
                        .cookie(sesion.csrf().cookie())
                        .header("X-XSRF-TOKEN", sesion.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(java.util.Map.of(
                                "nombreEmpresa", "Vendedor sin jefe",
                                "correo", correo("sinjefe"),
                                "contrasena", CLAVE,
                                "rol", "Vendedor",
                                "estado", "Activo",
                                "idEmpresa", empresa,
                                "diasSuscripcion", 0))))
                .andExpect(status().isBadRequest());
    }

}
