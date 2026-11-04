# Auditoría de seguridad de InvenPlay — informe final

Fecha: 3 de noviembre de 2026
Alcance: autenticación con sesión HTTP, autorización por roles, aislamiento
multiempresa, CSRF/CORS, soporte de empleados y adaptación del frontend.

> Este informe describe lo implementado y lo verificado. Lo que no se pudo
> probar se indica expresamente en la sección de pruebas y bloqueos.

---

## 1. Problemas encontrados

1. **El login no creaba autenticación real.** `/api/auth/login` validaba las
   credenciales y devolvía un JSON, pero no publicaba un `Authentication` en
   Spring Security. La identidad “vivía” en `localStorage`
   (`isLoggedIn`, `userId`, `empresaId`, `userRole`, `companyNit`, …), que el
   usuario podía editar.
2. **Rutas privadas abiertas.** `SecurityConfig` permitía públicamente
   `/api/auth/**`, `/api/inventario/**`, `/api/productos/**`,
   `/api/categorias`, `/api/unidades`, `/api/ventas/**`, `/api/reportes/**`
   y `/api/admin/**`.
3. **IDOR multiempresa.** Los controladores usaban el `idUsuario`/`idEmpresa`
   que enviaba el frontend. Cualquiera podía consultar inventario, ventas o
   reportes de otra empresa cambiando la URL.
4. **Sin usuario autenticado ni 401/403 JSON.** Las sesiones vencidas
   devolvían páginas de error HTML o redirecciones.
5. **Cierre de sesión falso.** El logout solo borraba `localStorage`; la
   sesión del servidor seguía viva.
6. **CSRF sin gestionar y CORS abierto.** No había token CSRF ni orígenes
   restringidos.
7. **Empleados a medias.** La entidad `Usuario` ya tenía `empresa`, pero la
   base no tenía `usuarios.id_empresa`; el login no resolvía la empresa
   efectiva y el aislamiento no se aplicaba.
8. **Riesgo de fijación de sesión.** No se rotaba el identificador al
   iniciar sesión.
9. **Suscripción.** No existía un control único que bloqueara los datos
   cuando la suscripción de la empresa vencía.

---

## 2. Archivos modificados y creados

### Backend — seguridad y sesión (nuevos)

| Archivo | Función |
|---|---|
| `config/UsuarioSesion.java` | Principal de la sesión (record) con empresa efectiva y authorities `ROLE_Administrador`, `ROLE_Empresa`, `ROLE_Empleado`. |
| `config/SesionServicio.java` | Construye/recarga la identidad, hereda la empresa del empleado, rota el id de sesión, publica el contexto y cierra la sesión. |
| `config/SesionConfig.java` | `HttpSessionSecurityContextRepository` compartido, sin URL rewriting. |
| `config/SesionUsuarioFilter.java` | Recarga cuenta/rol/empresa/estado en cada `/api/**` e invalida sesiones no válidas. |
| `config/CsrfCookieFilter.java` | Materializa la cookie `XSRF-TOKEN` cuando el token es diferido. |
| `config/ManejadorTokenCsrfSpa.java` | Comparación en claro por cabecera y XOR por formulario. |
| `config/MensajeErroresApi.java` | 401/403 JSON con códigos `NO_AUTENTICADO`, `ACCESO_DENEGADO`, `CSRF_INVALIDO`. |
| `config/SesionActual.java` | Identidad de la sesión y `empresaPermitida(...)`. |
| `config/SuscripcionInterceptor.java` | 403 `SUSCRIPCION_VENCIDA` para no administradores. |
| `config/WebConfig.java` | Registra el interceptor en inventario/ventas/reportes/productos. |
| `Controlador_principal/Controlador_Empresa.java` | `GET /api/empresa/empleados`, `/locales`, `/locales/{id}/inventario`, `/ventas-por-local` y `/ventas` (solo rol Empresa). |
| `Servicio/EmpresaServicio.java` | Locales de la empresa, inventario de cada local y ventas por local. |
| `BD/EmpleadoDto.java`, `BD/EmpresaAdminDto.java` | DTOs de empleado y de empresa con conteo. |
| `Servicio/RegistroServicio.java` | Registro público de empresas con 15 días de prueba y evidencia legal. |
| `BD/AceptacionLegal.java`, `BD/RegistroRequest.java` | Entidad y DTO del registro. |
| `Repositorio/RepositorioAceptacionLegal.java` | Persistencia de la aceptación legal. |
| `Servicio/IntentosLoginServicio.java` | Límite de 5 intentos fallidos por IP+correo cada 10 minutos. |
| `deploy/migracion-aceptaciones-legales.sql` | Crea `aceptaciones_legales` (idempotente). |

### Backend — archivos existentes modificados

- `config/SecurityConfig.java`: sesión, CSRF, CORS, reglas por ruta, filtros,
  handlers JSON.
- `Controlador_principal/Controlador_Principal.java`: login con sesión,
  `/csrf`, `/sesion`, `/logout`, `/suscripcion/{idUsuario}`, perfil y
  contraseña con id de sesión, borrado de cookies.
- `Controlador_principal/Controlador_Inventario.java`,
  `Controlador_Ventas.java`, `Controlador_Reportes.java`,
  `Controlador_Productos.java`: empresa efectiva desde la sesión; ids
  ajenos rechazados.
- `Controlador_principal/Controlador_Admin.java` y
  `Servicio/AdminServicio.java`: solo administrador, autoprotección, último
  administrador activo, empresa con empleados, listado de empresas para
  asociar empleados.
- `Servicio/PerfilServicio.java`: recibe el id de usuario de la sesión.
- `Repositorio/RepositorioUsuario.java`: `findConRelaciones`,
  `findConRelacionesPorCorreo`, conteo de administradores activos,
  `findEmpleadosDeEmpresa`.
- `resources/application.properties`: sesión, cookie y CORS por variables.
- `deploy/invenplay.env.example`, `deploy/migracion-sesion-empleados.sql`,
  `Invenplay.sql`.

### Frontend

- **Nuevo** `Frond/js/api.js`: cliente HTTP único con
  `credentials: 'include'`, bootstrap de CSRF, reintento ante 403
  `CSRF_INVALIDO`, 401 → login, logout real, descarga de PDF con
  credenciales y limpieza de las claves de identidad de `localStorage`.
- `Frond/js/login.js`: CSRF previo, `Api.json`, sin `localStorage`, redirección
  por rol (Empresa → panel empresa).
- `Frond/js/dashboard.js`: sesión desde `/api/auth/sesion`, todas las
  peticiones por `Api`, PDF con credenciales, logout real, empresa del
  empleado y enlace al panel de empresa.
- `Frond/js/admin.js`: sesión y `Api`, formulario de empleado con empresa
  obligatoria y conteo de empleados, corrección del listener de rol.
- `Frond/js/restablecer.js`: `Api` + CSRF.
- **Nuevos** `Frond/js/empresa.js`, `Frond/css/empresa.css`,
  `Frond/Dashboar-empresa.html`: panel de consulta por locales (resumen con
  ganancia neta, gráfica de ventas por local, tarjetas de locales, inventario
  de cada local en un modal, pestaña de ventas generales con filtros y
  configuración). La empresa no vende ni registra productos.
- `Frond/js/dashboard.js` y `Frond/Dashboar-inicio.html`: botones **Restar** y
  **Eliminar** en el inventario del local, con modal de motivo y registro.
- `Frond/Contacto.html`: página de contacto con botón directo a WhatsApp
  (`wa.me/573243100882`), enlazada desde el login y los paneles.
- HTML (`Index`, `Dashboar-inicio`, `Dashboard-admin`, `Restablecer`,
  `Dashboar-empresa`): orden `config.js` → `api.js` → script de página y
  versiones para caché.
- `Frond/js/registro.js` y `Frond/Registro.html`: registro real de la empresa
  (nombre, NIT, correo, contraseña de 8+, teléfono opcional, aceptación
  legal), con `Api` y CSRF; al crear la cuenta entra directo al panel.

### Pruebas

- **Nuevo** `Back/src/test/java/com/invenplay/demo/config/SeguridadSesionTest.java`
  (12 pruebas de autenticación, autorización, CSRF, aislamiento y empleados).

---

## 3. Cambios en el backend

- **Sesión real**: login manual (reutilizando `ContrasenaServicio`, con
  migración transparente de texto plano a BCrypt), rotación del id de sesión,
  contexto guardado explícitamente en la sesión HTTP.
- **Cookie**: `INVENPLAY_SESSION`, `HttpOnly`, `Secure` configurable
  (`SESSION_COOKIE_SECURE`), `SameSite` configurable (`Lax` por defecto),
  `Path=/`, sin URL rewriting; expiración `SESSION_TIMEOUT` (30m).
- **CSRF**: cookie `XSRF-TOKEN` + cabecera `X-XSRF-TOKEN`; obligatorio
  también en el login (el frontend bootstrapea antes). Reintento único si el
  token caduca.
- **CORS**: orígenes desde `CORS_ALLOWED_ORIGINS`, credenciales permitidas,
  cabeceras explícitas, `Content-Disposition` expuesto; el arranque falla si
  hay comodines.
- **Autorización**:
  - públicos: `GET /api/auth/csrf`, `POST /api/auth/login`,
    `POST /api/auth/registro`, `OPTIONS /**`, `/error`;
  - `Administrador`: `/api/admin/**`;
  - `Empresa`: `/api/empresa/**`;
  - autenticados: `/api/auth/**`, `/api/inventario/**`, `/api/ventas/**`,
    `/api/reportes/**`, `/api/productos/**`, `/api/categorias`,
    `/api/unidades`;
  - cualquier otra ruta: `denyAll()`.
- **Aislamiento**: la empresa sale siempre de la sesión. Un id distinto
  provoca 403 (`empresaPermitida`). El administrador puede consultar
  cualquier empresa.
- **Inventario por local**: `inventario.id_empleado` identifica al local dueño
  de cada producto. El inventario directo (`/api/inventario/**`) es solo para
  empleados; la empresa consulta `/api/empresa/locales/{id}/inventario`.
- **Empleados**: conservan su `idUsuario` y heredan de la empresa `idEmpresa`,
  NIT, prefijo de SKU, suscripción y reportes. Cada empleado es un **local**
  con su propio inventario (`inventario.id_empleado`) y sus propias ventas;
  la empresa los consulta por separado desde su panel. Sin empresa válida no
  pueden iniciar sesión (403). Un empleado solo pertenece a una empresa
  (columna única `id_empleado`).
- **Suscripción**: el interceptor bloquea inventario/ventas/reportes/productos
  cuando la suscripción efectiva venció (excepto administrador).
- **Perfil y contraseña**: se actualizan sobre el id de la sesión; los ids del
  cuerpo se ignoran.
- **Endpoints de identidad**: `/api/auth/sesion` devuelve usuario, empresa
  efectiva y resumen; `/api/auth/logout` invalida la sesión y borra cookies.
- **Registro público** (`POST /api/auth/registro`): crea la cuenta con rol
  Empresa, 15 días de prueba y guarda la aceptación legal (fecha, versiones,
  IP y navegador) en `aceptaciones_legales`; deja la sesión iniciada.
- **Límite de intentos**: 5 fallos de login por IP+correo en 10 minutos;
  al superarlos responde 429. Se limpia al iniciar sesión correctamente.
- **Sesión única por cuenta**: mientras una cuenta tiene una sesión activa,
  un segundo inicio de sesión responde `409` con `codigo: SESION_ACTIVA`.
  El registro (`SessionRegistry`) se libera al cerrar sesión o al caducar.
- **Latido del dashboard**: las páginas privadas envían
  `POST /api/auth/latido` cada 10 segundos mientras están visibles. Si no
  hay latido durante 30 segundos, la sesión se considera abandonada y se
  invalida en la siguiente petición (o al volver a entrar).
- **Cierre de sesión forzado**: el administrador puede marcar como expirada
  la sesión de un usuario (`POST /api/admin/usuarios/{id}/cerrar-sesion`);
  el filtro la invalida en la siguiente petición del usuario.
- **Cuenta de administrador protegida**: no se puede editar, cambiar de
  rol/estado, ajustar suscripción ni eliminar desde el panel, y no se pueden
  crear nuevos administradores desde ahí.
- **Ganancia neta**: se calcula por venta como
  `(precio_unitario - costo_unitario) * cantidad`; el panel de empresa la
  muestra por local y en la pestaña de ventas.
- **Ajustes de inventario**: el local puede restar unidades o eliminar un
  producto. Exige un motivo (mínimo 5 caracteres) y lo registra en
  `movimientos_inventario` (tipo, cantidad, producto, local y fecha).
- **Respuestas**: 401 `NO_AUTENTICADO`, 403 `ACCESO_DENEGADO`,
  403 `CSRF_INVALIDO`, 403 `SUSCRIPCION_VENCIDA`, todas en JSON.

---

## 4. Cambios en el frontend

- `api.js` centraliza **todo** el acceso HTTP: `credentials: 'include'`,
  `Accept`, CSRF, JSON/blob, errores normalizados, redirección al login en
  401 y logout real. Ya no queda ningún `fetch` suelto en las pantallas.
- `login.js` pide el token CSRF, inicia sesión con `Api` y redirige según el
  rol. No guarda nada de identidad en `localStorage`.
- `dashboard.js` valida la sesión contra `/api/auth/sesion`, usa la empresa de
  la sesión para todas las consultas, descarga el PDF con credenciales y
  cierra sesión en el servidor. Para un empleado muestra la empresa a la que
  pertenece.
- `admin.js` valida sesión de administrador, crea/edita empleados con empresa
  obligatoria, muestra el conteo de empleados por empresa y usa `Api` para
  todo. Se corrigió el listener de rol (`actualizarCamposRol`).
- `restablecer.js` usa `Api` y CSRF.
- `empresa.js` (panel de empresa) consume la sesión y las APIs reales:
  resumen, empleados, inventario, ventas, reportes y configuración. La
  cabecera muestra el tiempo restante de la suscripción.
- El panel operativo muestra en la cabecera la empresa del empleado
  (`Empresa: …`), no solo en los ajustes.
- Los scripts se cargan en orden `config.js` → `api.js` → página y con
  versiones para evitar caché vieja.
- `localStorage` solo conserva datos no sensibles: aceptación legal
  (`invenplayAceptacionLegal`) y preferencias de tema (cookie). Las claves de
  identidad se eliminan al iniciar sesión.

---

## 5. Cambios en la base de datos

**Migraciones preparadas** (y ya aplicadas solo en la base local de
desarrollo): `deploy/migracion-sesion-empleados.sql` y
`deploy/migracion-aceptaciones-legales.sql`, ambas idempotentes.

| Cambio | Impacto |
|---|---|
| `usuarios.id_empresa integer NULL` | Asocia empleados a su empresa. Las cuentas existentes quedan en `NULL` y siguen funcionando. |
| `usuarios.nit` pasa a `NULL` | Necesario para empleados (heredan el NIT). PostgreSQL admite varios `NULL`. |
| FK `id_empresa → usuarios(id_usuario) ON DELETE RESTRICT` | No se puede borrar una empresa con empleados. |
| `CHECK (id_empresa IS NULL OR id_empresa <> id_usuario)` | Un usuario no es su propia empresa. |
| Índice `usuarios_id_empresa_idx` | Listar/validar empleados por empresa. |
| Tabla `aceptaciones_legales` | Evidencia de la aceptación de Términos y Política de Datos: usuario, correo, versiones, fecha, IP y navegador. |

- No se crean ni eliminan tablas, no se borran datos.
- `Invenplay.sql` ya incluye el esquema migrado para instalaciones nuevas.
- **En producción no se ha ejecutado**: requiere respaldo previo.
- Empleados antiguos quedarían con `id_empresa NULL` y no podrían iniciar
  sesión hasta que un administrador los asocie.

Antes de migrar, revisar:

```sql
SELECT id_usuario, correo, nombre_empresa
FROM usuarios
WHERE id_rol = (SELECT id_rol FROM roles WHERE nombre = 'Empleado')
  AND id_empresa IS NULL;
```

---

## 6. Pruebas ejecutadas y resultados

### Automáticas

```powershell
cd Back
.\mvnw.cmd test
```

**Resultado: 24 pruebas, 0 fallos, 0 errores.**

| Clase | Pruebas | Resultado |
|---|---|---|
| `SeguridadSesionTest` (nueva) | 21 | ✅ |
| `ContrasenaServicioTest` | 2 | ✅ |
| `DemoApplicationTests` | 1 | ✅ |

`SeguridadSesionTest` cubre:

1. El endpoint CSRF entrega token y cookie `XSRF-TOKEN`.
2. Login sin token CSRF → 403 `CSRF_INVALIDO`.
3. Sin sesión → 401 en `/api/auth/sesion`, `/api/inventario`, `/api/ventas`,
   `/api/reportes`, `/api/empresa/empleados` y `/api/admin/usuarios`.
4. Credenciales incorrectas → 401.
5. El rol del formulario se ignora: manda el rol guardado en la base de
   datos (el login solo usa correo y contraseña).
6. Login correcto → 200, sesión creada y `/api/auth/sesion` devuelve la
   identidad.
7. Logout → 200 y la sesión deja de ser válida (401).
8. Empresa no puede entrar a `/api/admin/**`.
9. Empleado no puede entrar a `/api/empresa/**` ni `/api/admin/**`.
10. Una empresa no puede consultar inventario, ventas ni reportes de otra
    (403).
11. El empleado conserva su id y hereda empresa y suscripción; opera el
    inventario de su empresa y no el de otra.
12. La empresa solo ve sus propios empleados.
13. El registro público crea la empresa, la deja autenticada y guarda la
    aceptación legal.
14. El registro sin aceptar los términos → 400.
15. El registro con un correo ya usado → 400.
16. Un segundo inicio de sesión de la misma cuenta → 409 `SESION_ACTIVA`;
    tras cerrar la primera sesión, el login vuelve a funcionar.
17. La cuenta de administrador no se puede editar (ni la propia ni la de
    otro administrador) y no se pueden crear administradores desde el panel.
18. El administrador cierra la sesión de un usuario: su siguiente petición
    responde 401 y después puede volver a iniciar sesión.
19. El latido del dashboard mantiene la sesión activa mientras la página
    está visible.
20. Inventario y ventas separados por local: el local A no ve el producto del
    local B, la venta descuenta el stock del local y la empresa ve el resumen
    y las ventas por local; un local de otra empresa responde 404.
21. El ajuste de inventario exige motivo, resta stock o elimina el producto y
    deja el registro correspondiente en `movimientos_inventario`.

Los usuarios de prueba se crean dentro de la transacción de cada test y se
revierten; además quedan los 3 locales de prueba (`local1`, `local2`,
`local3`) y las 3 cuentas reales.

### Manuales (HTTP contra el backend real, en esta sesión)

- Login 200 con cookie `INVENPLAY_SESSION` HttpOnly; `/api/auth/sesion` 200.
- Logout 200 y después `/api/auth/sesion` 401.
- Credenciales inválidas 401 con mensaje genérico.
- CSRF ausente/inválido 403; preflight CORS 200 con el origen permitido.
- Empresa consultando otra empresa 403; empleado en `/api/admin/**` 403;
  administrador en `/api/empresa/**` 403.
- Creación/edición de empleado desde el panel de administrador y herencia de
  NIT, prefijo y suscripción.
- Panel de empresa con datos reales: verificado con un DOM y una API
  simulados (33 comprobaciones) y por HTTP (endpoints 200).

### No ejecutadas / no verificables aquí

- **Navegador real**: el entorno de trabajo bloquea Chrome (named pipes), así
  que la interfaz se validó con pruebas de DOM simuladas y HTTP, no con un
  navegador. Se recomienda una prueba manual final en Chrome/Firefox.
- **Producción (Contabo)**: no se probó contra el servidor ni la base real.
- **Envío de correo**: eliminado. No hay SMTP ni recuperación por correo; el
  contacto es por WhatsApp.
- **Caducidad de sesión por inactividad**: 30 segundos sin latido del
  dashboard; no se esperó el tiempo en una prueba.

---

## 7. Configuraciones necesarias en Contabo

### 7.1 `/etc/invenplay/invenplay.env`

```bash
SERVER_PORT=8080
DB_URL=jdbc:postgresql://localhost:5432/invenplay
DB_USERNAME=invenplay
DB_PASSWORD=...            # rotar, no reutilizar la de desarrollo
CORS_ALLOWED_ORIGINS=https://invenplay.com,https://www.invenplay.com
SESSION_TIMEOUT=30d
SESSION_COOKIE_SECURE=true
SESSION_COOKIE_SAME_SITE=Lax
```

Permisos: `root:invenplay`, `chmod 640`.

### 7.2 Otros requisitos

- **HTTPS obligatorio**: con `SESSION_COOKIE_SECURE=true` las cookies solo
  viajan por TLS. Certificado con Certbot.
- **Nginx**: `proxy_pass http://127.0.0.1:8080` para `/api/`, estáticos desde
  `/var/www/invenplay`, `client_max_body_size` y bloqueo de rutas ocultas.
- **systemd**: `invenplay.service` con `EnvironmentFile`, usuario `invenplay`,
  reinicio automático.
- **PostgreSQL**: usuario `invenplay` (no `postgres`), respaldos diarios con
  `deploy/backup-invenplay.sh`.
- **Firewall**: solo 22, 80 y 443.
- **Rotar secretos** que aparecen en el repositorio/historial (contraseña de
  la base de datos).

---

## 8. Comandos exactos de despliegue

### 8.1 En el PC (compilar y subir)

```powershell
cd "C:\Users\andre\OneDrive\Documentos\Proyectos github\Invenplay\Back"
.\mvnw.cmd clean package -DskipTests

scp .\target\demo-0.0.1-SNAPSHOT.jar usuario@IP_DEL_SERVIDOR:/tmp/invenplay.jar
scp ..\deploy\migracion-sesion-empleados.sql usuario@IP_DEL_SERVIDOR:/tmp/migracion-sesion-empleados.sql
scp ..\deploy\migracion-aceptaciones-legales.sql usuario@IP_DEL_SERVIDOR:/tmp/migracion-aceptaciones-legales.sql

cd ..\Frond
scp -r .\* usuario@IP_DEL_SERVIDOR:/tmp/frond/
```

### 8.2 En el servidor

```bash
# 1) Respaldo de la base ANTES de la migración
sudo -u postgres pg_dump -Fc invenplay > /var/backups/invenplay-antes-seguridad.dump

# 2) Migraciones (idempotentes)
sudo -u postgres psql -d invenplay -v ON_ERROR_STOP=1 \
  -f /tmp/migracion-sesion-empleados.sql
sudo -u postgres psql -d invenplay -v ON_ERROR_STOP=1 \
  -f /tmp/migracion-aceptaciones-legales.sql

# 3) Nuevo JAR
sudo mv /tmp/invenplay.jar /opt/invenplay/invenplay.jar
sudo chown invenplay:invenplay /opt/invenplay/invenplay.jar
sudo chmod 640 /opt/invenplay/invenplay.jar

# 4) Variables de entorno (revisar CORS y cookies seguras)
sudo nano /etc/invenplay/invenplay.env

# 5) Reiniciar el backend
sudo systemctl restart invenplay
sudo systemctl status invenplay

# 6) Frontend
sudo rm -rf /var/www/invenplay/*
sudo mv /tmp/frond/* /var/www/invenplay/
sudo chown -R www-data:www-data /var/www/invenplay
sudo chmod -R 755 /var/www/invenplay

# 7) Nginx (solo si cambió la configuración)
sudo nginx -t && sudo systemctl reload nginx
```

### 8.3 Verificación después de desplegar

```bash
curl -i https://invenplay.com/api/auth/csrf          # 200 + Set-Cookie XSRF-TOKEN
curl -i https://invenplay.com/api/inventario/1       # 401 NO_AUTENTICADO
curl -i https://invenplay.com/api/admin/usuarios     # 401
```

En el navegador: iniciar sesión, comprobar que la cookie `INVENPLAY_SESSION`
es `HttpOnly` y `Secure`, navegar el dashboard, cerrar sesión y comprobar que
`/api/auth/sesion` responde 401.

---

## 9. Problemas pendientes y bloqueos

1. **Migraciones en producción sin ejecutar.** Deben hacerse con el respaldo
   del paso 8.2: `usuarios.id_empresa` (empleados) y `aceptaciones_legales`
   (registro). Sin la primera, el login responde 500.
2. **HTTPS y `SESSION_COOKIE_SECURE=true`.** Si se activa `Secure` sin TLS,
   el navegador no envía la cookie de sesión.
3. **Registro sin verificación de correo.** Cualquiera puede crear una cuenta
   de prueba con un correo inventado. Para producción conviene añadir
   aprobación del administrador o verificación externa.
4. **Contacto por WhatsApp.** La atención depende de WhatsApp; no hay correo
   de soporte ni recuperación automática de contraseña. El administrador
   restablece la contraseña desde el panel.
5. **Prueba en navegador real pendiente** (no automatizable en este entorno).
6. **Granularidad por empleado.** Hoy todo empleado puede operar inventario y
   ventas de su empresa; no hay permisos finos por módulo. Si se necesitan,
   hay que añadir un modelo de permisos.
7. **Límite de intentos y sesión única en memoria.** Ambos funcionan en una
   sola instancia; con varias habría que moverlos a un almacén compartido
   (Redis o la base de datos).
8. **Credenciales de desarrollo en `application.properties`** y en el
   historial del repositorio: rotarlas antes de producción.
9. **`spring.jpa.open-in-view`** sigue activado (aviso de rendimiento, no de
   seguridad).
10. **Estado del repositorio**: la auditoría de seguridad está en el commit
    `a9d30ab`; los cambios de esta sesión (panel de empresa, endpoint
    `/api/empresa/empleados`, registro público, pruebas y ajustes de frontend)
    están **sin commitear**. No se ha hecho push.
