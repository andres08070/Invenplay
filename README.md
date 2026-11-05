# InvenPlay

Página web para inventariado de tiendas.

## Datos del proveedor

InvenPlay se declara como obra de **Andrés Iván González Guerrero**, persona natural, C.C. **1077294332**, domicilio **Calle 12 #43-81-1, La Primavera, Colombia**, teléfono **+57 324 310 0882**, correo **andresivan0807@gmail.com**.

Los datos que aparecen en los documentos legales se actualizan en un solo archivo:

`Frond/js/legal-config.js`

Si la venta se hace mediante una empresa, cambia allí la razón social y el NIT.

## Documentos legales

Antes de publicar o vender la aplicación:

1. Completa los datos reales del proveedor en `Frond/js/legal-config.js`.
2. Revisa con un abogado colombiano los documentos publicados:
   - `Frond/Terminos.html`
   - `Frond/Privacidad.html`
   - `Frond/Cookies.html`

## Desarrollo local

- Backend: en `Back/`, ejecuta `.\mvnw.cmd spring-boot:run` y queda en `http://localhost:8080`.
- Frontend: abre `Frond/Index.html` con Live Server (`http://127.0.0.1:5500`).

`Frond/js/config.js` arma la URL de la API con el **mismo hostname** de la página. No mezcles `localhost` en la página con `127.0.0.1` en la API (o al revés): el navegador los trata como sitios distintos, no envía la cookie `XSRF-TOKEN` y el login falla con "Token CSRF inválido o ausente". Los orígenes permitidos por defecto están en `app.cors.allowed-origins` (`application.properties`).

## Empleados

Un empleado es una cuenta con rol `Empleado` asociada a **una sola** empresa (columna `usuarios.id_empleado`). Es el **local** de la empresa: cada local tiene su **propio inventario** (`inventario.id_empleado`) y registra sus **propias ventas**, y la empresa los consulta por separado desde su panel.

- Se crean y editan desde `Dashboard-admin.html` con rol `Empleado`: el formulario muestra el campo **Empresa** (obligatorio) y oculta el NIT.
- Un empleado no puede quedar sin empresa, ni asociarse a una cuenta que no sea de rol `Empresa`, ni a su propia cuenta. La relación es una sola columna, así que no puede pertenecer a dos empresas.
- Solo el administrador gestiona usuarios: `/api/admin/**` responde 403 a empresa y empleado.
- `GET /api/admin/empresas` lista las empresas con cuántos empleados tiene cada una (es lo que llena el desplegable del formulario).
- En el panel operativo, el empleado ve en la cabecera el nombre de la empresa a la que pertenece (además de los ajustes).
- El inventario del panel operativo es el de **su local**: puede buscarlo por nombre, código o categoría, ordenarlo por mayor o menor stock y filtrar stock bajo, agotados o disponibles.
- Cada producto tiene botones **Restar** y **Eliminar**. Antes de ejecutar el cambio se pide el **motivo** (mínimo 5 caracteres) y queda registrado en `movimientos_inventario` con fecha, local, producto, tipo y cantidad.
- La cuenta de empresa ya **no vende ni guarda productos**: solo consulta el panel de locales.

## Inicio de sesión

El login solo pide **correo y contraseña**. El rol y el panel de destino se toman de la base de datos; ya no hay que elegir el rol en el formulario.

Una cuenta puede tener **varias sesiones abiertas a la vez** (varios dispositivos o pestañas): el segundo inicio de sesión ya no se bloquea ni responde `409 SESION_ACTIVA`. El administrador sigue viendo quién está en línea y puede cerrar sus sesiones desde el panel.

**Volver atrás cierra la sesión:** si en una página privada se usa el botón “atrás” del navegador, la aplicación cierra la sesión en el servidor y vuelve al login. Lo mismo ocurre si el navegador restaura la página desde su caché (atrás/adelante).

**Cierre por inactividad del dashboard:** mientras una página privada está visible envía un latido cada 10 segundos (`POST /api/auth/latido`). Si el dashboard deja de estar activo (pestaña cerrada, en segundo plano o fuera de la aplicación) durante **30 segundos**, la sesión se cierra y hay que volver a entrar. Mientras el dashboard está abierto y visible, el latido mantiene la sesión viva; el servidor tiene **5 minutos** de respaldo.

El registro se apoya en el `SessionRegistry` de Spring Security y se limpia al cerrar sesión o al caducar.

## Panel de administración

- **La cuenta de administrador está protegida**: no se puede editar, cambiar de rol o estado, ajustar su suscripción ni eliminar desde el panel, y tampoco se pueden crear más administradores desde ahí (si algún día hiciera falta, se crea por SQL).
- En la lista de usuarios, cada cuenta con sesión abierta muestra **“● En línea”** y el botón de **cerrar sesión activa**. Al usarlo, el usuario queda desconectado en su siguiente petición y puede volver a entrar normalmente.
- El administrador no puede cerrar su propia sesión desde el panel (para eso está el botón de Cerrar sesión).

## Panel Empresa

`Frond/Dashboar-empresa.html` es el panel de consulta de la cuenta con rol `Empresa`. Estilos en `Frond/css/empresa.css` y lógica en `Frond/js/empresa.js`.

Es un panel **solo de consulta**: la empresa no vende, no registra productos y no ve un inventario mezclado. Trabaja por **locales** (sus empleados):

- **Dashboard**: número de locales, productos y stock bajo en total, ventas de los últimos 30 días, **ganancia neta** y una **gráfica de ventas por local** para ver cuál vendió más. La cabecera muestra el **tiempo restante de la suscripción**.
- **Resumen por local**: una fila por local con productos, stock, stock bajo, ventas de 30 días y **ganancia de 30 días**; el botón **Ver inventario** abre el inventario de ese local.
- **Locales**: tarjetas por empleado con su inventario y sus ventas; el inventario de cada local se consulta en un modal con búsqueda.
- **Ventas**: todas las ventas de los locales (o de uno concreto), con filtros de 7/30/90 días y por local, total vendido, **ganancia neta**, cantidad de ventas, ticket promedio y la ganancia de cada venta. Endpoint `GET /api/empresa/ventas`.
- **Configuración**: nombre y correo (se guardan en `/api/auth/perfil`), cambio de contraseña, estado de la suscripción y **temas de color** (clásico, océano, bosque, atardecer y lavanda).

Endpoints nuevos, siempre acotados a la empresa de la sesión:

- `GET /api/empresa/locales`
- `GET /api/empresa/locales/{idEmpleado}/inventario`
- `GET /api/empresa/ventas-por-local?dias=30`
- `GET /api/empresa/ventas?dias=30&idEmpleado=`

`/api/empresa/**` responde solo al rol `Empresa`; un empleado o un administrador reciben 403. El inventario directo (`/api/inventario/**`) es solo para el rol `Empleado` (su local); la cuenta de empresa recibe 403 y para eso usa los endpoints de locales.

## Datos de prueba

`deploy/datos-prueba-locales.sql` crea **3 locales** de la empresa de ejemplo (`empresa@gmail.com`) con 6 productos cada uno y ventas de los últimos días:

| Local | Correo | Contraseña |
|---|---|---|
| Local Uno | `local1@invenplay.test` | `PruebaLogin2026` |
| Local Dos | `local2@invenplay.test` | `PruebaLogin2026` |
| Local Tres | `local3@invenplay.test` | `PruebaLogin2026` |

Ejecuta el script una sola vez sobre una base sin esas ventas. Con estos locales el panel de empresa muestra la gráfica, el resumen por local, la ganancia neta y la pestaña de Ventas con datos.

## Registro de cuentas

El registro público está **deshabilitado**: las cuentas de empresa y empleado se crean únicamente desde `Dashboard-admin.html` con la cuenta de administrador. No hay página de “Crear cuenta” ni endpoint público de registro.

## Contacto por WhatsApp

La atención es por **WhatsApp: +57 324 310 0882**.

- `Contacto.html` es la página de contacto con el botón directo a `wa.me/573243100882` y un mensaje inicial.
- El enlace está en el inicio de sesión (“¿Olvidaste tu contraseña o necesitas ayuda?”) y en el menú lateral de los paneles (“Soporte”).
- La aplicación **no envía correos**: no hay SMTP, ni recuperación por correo, ni formulario de contacto por correo. Si un usuario olvida su contraseña, escribe por WhatsApp y el administrador la restablece desde el panel de usuarios.

## Base de datos

El respaldo completo de PostgreSQL está en `Invenplay.sql` (esquema, funciones, triggers, índices y datos). Es el mismo esquema que usan las entidades JPA, con el respaldo de la base actual.

Para recrear la base en un equipo nuevo, con PostgreSQL 18 instalado:

```powershell
& "C:\Program Files\PostgreSQL\18\bin\createdb.exe" -U postgres invenplay
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d invenplay -f Invenplay.sql
```

Si solo necesitas el esquema (sin datos), usa los archivos versionados:

```powershell
& "C:\Program Files\PostgreSQL\18\bin\createdb.exe" -U postgres invenplay
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d invenplay -f deploy\esquema-invenplay.sql
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d invenplay -f deploy\datos-base.sql
```

- `deploy/esquema-invenplay.sql` es la copia exacta del esquema de la base de desarrollo (sin datos ni contraseñas). Cualquier cambio de esquema debe reflejarse ahí.
- `deploy/datos-base.sql` carga los catálogos que la aplicación necesita (roles, estados, unidades de medida y categorías). Es idempotente.
- La cuenta de administrador no se incluye: se crea aparte con su hash BCrypt.

Importante:

- El archivo contiene datos reales. No lo publiques, no lo envíes a clientes y no lo subas a repositorios públicos.
- Está en `.gitignore` por esa razón.
- Antes de vender o entregar el software, genera un respaldo limpio sin datos personales o anonimiza la información.
- Los scripts incrementales de `Back/sql/` siguen siendo útiles para actualizar una base existente.
- Si la base es anterior a la sesión con empleados, aplica una vez `deploy/migracion-sesion-empleados.sql`. Sin la columna `usuarios.id_empresa` el inicio de sesión responde error 500, porque la entidad `Usuario` y la consulta de acceso ya la usan.
- Si la base es anterior al inventario por local, aplica `deploy/migracion-inventario-locales.sql`: agrega `inventario.id_empleado`, cambia las restricciones de unicidad a `(empresa, local, código)` y asigna los productos existentes al primer empleado de cada empresa.
- Si la base es anterior a los ajustes de inventario, aplica `deploy/migracion-inventario-movimientos.sql` para crear `movimientos_inventario` (motivo, tipo, cantidad y fecha de cada resta o eliminación).
- Si la base del servidor no coincide con la de desarrollo (le falta `movimientos_inventario`, tiene `ventas.id_empleado` o las FK están en `RESTRICT`), aplica `deploy/migraciones-produccion/06-alinear-esquema-local.sql`. Deja el esquema idéntico al local.

## Antes de publicar en producción

Cambios ya implementados:

- CORS configurable con `CORS_ALLOWED_ORIGINS`.
- Credenciales de base de datos por variables de entorno (`DB_*`).
- **Sin configuración de correo/SMTP**: la atención es por WhatsApp y no se envían correos desde la aplicación.
- Frontend preparado para el mismo dominio (`PROD_URL: ''` en `Frond/js/config.js`).
- Contraseñas con BCrypt y migración automática de las antiguas.
- Archivos listos en `deploy/`: systemd, Nginx, variables de entorno y respaldos.

Antes de abrir al público:

- Rotar la contraseña de la base de datos; las actuales están en el historial del repositorio.
- Crear un usuario de PostgreSQL distinto de `postgres`.
- Publicar solo el contenido de `Frond/` en `/var/www`; nunca `Invenplay.sql`.
- Configurar HTTPS, firewall y respaldos automáticos.
- Revisar los endpoints públicos: solo el login y el CSRF deben ser accesibles sin sesión.
