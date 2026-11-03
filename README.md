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
3. Registra la aceptación legal en el backend cuando se cree el usuario.
4. Consulta la guía completa en `Documentacion/Legal/Guia_Legal_InvenPlay.md`.
5. Usa la plantilla de venta/licencia en `Documentacion/Legal/Contrato_Licencia_Uso_InvenPlay.md`.

## Desarrollo local

- Backend: en `Back/`, ejecuta `.\mvnw.cmd spring-boot:run` y queda en `http://localhost:8080`.
- Frontend: abre `Frond/Index.html` con Live Server (`http://127.0.0.1:5500`).

`Frond/js/config.js` arma la URL de la API con el **mismo hostname** de la página. No mezcles `localhost` en la página con `127.0.0.1` en la API (o al revés): el navegador los trata como sitios distintos, no envía la cookie `XSRF-TOKEN` y el login falla con "Token CSRF inválido o ausente". Los orígenes permitidos por defecto están en `app.cors.allowed-origins` (`application.properties`).

## Empleados

Un empleado es una cuenta con rol `Empleado` asociada a **una sola** empresa (columna `usuarios.id_empresa`). No tiene NIT ni suscripción propios: ambos se heredan de la empresa, igual que el inventario, las ventas y los reportes. Por eso, al iniciar sesión ve el mismo dashboard que la cuenta de empresa, pero con los datos de su empresa.

- Se crean y editan desde `Dashboard-admin.html` con rol `Empleado`: el formulario muestra el campo **Empresa** (obligatorio) y oculta el NIT.
- Un empleado no puede quedar sin empresa, ni asociarse a una cuenta que no sea de rol `Empresa`, ni a su propia cuenta. La relación es una sola columna, así que no puede pertenecer a dos empresas.
- Solo el administrador gestiona usuarios: `/api/admin/**` responde 403 a empresa y empleado.
- `GET /api/admin/empresas` lista las empresas con cuántos empleados tiene cada una (es lo que llena el desplegable del formulario).
- En el panel operativo, el empleado ve en la cabecera el nombre de la empresa a la que pertenece (además de los ajustes).

## Inicio de sesión único

Cada cuenta admite **una sola sesión activa**. Si se intenta iniciar sesión desde otro dispositivo mientras la sesión sigue viva, la API responde `409` con `codigo: "SESION_ACTIVA"` y el mensaje “Esta cuenta ya tiene una sesión activa en otro dispositivo”. Hay que cerrar sesión en el primer dispositivo o esperar a que caduque (30 minutos).

El registro se apoya en el `SessionRegistry` de Spring Security y se limpia al cerrar sesión o al caducar.

## Panel de administración

- **La cuenta de administrador está protegida**: no se puede editar, cambiar de rol o estado, ajustar su suscripción ni eliminar desde el panel, y tampoco se pueden crear más administradores desde ahí (si algún día hiciera falta, se crea por SQL).
- En la lista de usuarios, cada cuenta con sesión abierta muestra **“● En línea”** y el botón de **cerrar sesión activa**. Al usarlo, el usuario queda desconectado en su siguiente petición y puede volver a entrar normalmente.
- El administrador no puede cerrar su propia sesión desde el panel (para eso está el botón de Cerrar sesión).

## Panel Empresa

`Frond/Dashboar-empresa.html` es el panel de gestión de la cuenta con rol `Empresa`. Estilos en `Frond/css/empresa.css` y lógica en `Frond/js/empresa.js`.

Al iniciar sesión, la cuenta de empresa entra aquí; el empleado y el administrador siguen entrando al panel operativo (`Dashboar-inicio.html`). Desde el sidebar se puede abrir ese panel operativo, que es donde se registran productos y ventas y se descargan los reportes.

Todo el panel usa datos reales de la API y de la sesión:

- **Dashboard**: productos, stock bajo, ventas e ingresos del día, ingresos de los últimos 7 días y últimas ventas. La cabecera muestra el **tiempo restante de la suscripción**.
- **Empleados**: los empleados de la empresa (`GET /api/empresa/empleados`), con estado y fecha de alta. Se crean y asignan desde el panel del administrador.
- **Inventario**: productos reales con búsqueda y filtro por stock. El alta de productos se hace en el panel operativo.
- **Ventas**: ingresos totales, ticket promedio, ingresos por categoría e historial. La venta se registra en el panel operativo.
- **Configuración**: nombre y correo (se guardan en `/api/auth/perfil`), cambio de contraseña, estado de la suscripción y **temas de color** (clásico, océano, bosque, atardecer y lavanda).

`/api/empresa/**` responde solo al rol `Empresa`; un empleado o un administrador reciben 403. Si la suscripción venció, el panel muestra el aviso y la API bloquea inventario y ventas.

## Registro de empresas

`Frond/Registro.html` crea la cuenta de la empresa en el backend (`POST /api/auth/registro`):

- pide nombre de la empresa, NIT, correo, contraseña (mínimo 8 caracteres) y teléfono opcional;
- exige aceptar los Términos y la Política de Tratamiento de Datos; la aceptación se guarda en `aceptaciones_legales` con fecha, versiones, IP y navegador;
- crea la cuenta con rol `Empresa` y **15 días de prueba** (`app.registro.dias-prueba`), que el administrador puede ajustar;
- al terminar deja la sesión iniciada y abre el panel de empresa.

## Base de datos

El respaldo completo de PostgreSQL está en `Invenplay.sql` (esquema, funciones, triggers, índices y datos). Es el mismo esquema que usan las entidades JPA, con el respaldo de la base actual.

Para recrear la base en un equipo nuevo, con PostgreSQL 18 instalado:

```powershell
& "C:\Program Files\PostgreSQL\18\bin\createdb.exe" -U postgres invenplay
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d invenplay -f Invenplay.sql
```

Importante:

- El archivo contiene datos reales. No lo publiques, no lo envíes a clientes y no lo subas a repositorios públicos.
- Está en `.gitignore` por esa razón.
- Antes de vender o entregar el software, genera un respaldo limpio sin datos personales o anonimiza la información.
- Los scripts incrementales de `Back/sql/` siguen siendo útiles para actualizar una base existente.
- Si la base es anterior a la sesión con empleados, aplica una vez `deploy/migracion-sesion-empleados.sql`. Sin la columna `usuarios.id_empresa` el inicio de sesión responde error 500, porque la entidad `Usuario` y la consulta de acceso ya la usan.
- Si la base es anterior al registro público, aplica `deploy/migracion-aceptaciones-legales.sql` para crear `aceptaciones_legales`.

## Documentación DNDA

El manual técnico actualizado, con la sección legal y de protección de datos, está en:

`Documentacion/Manual Técnico y Guía de Registro DNDA - Invenplay.pdf`

Incluye al autor y titular **Andrés Iván González Guerrero, C.C. 1077294332**. Para regenerarlo:

```bash
python DNDA/build/generar_manual_dnda.py
```

## Antes de publicar en producción

La guía completa está en `Documentacion/Despliegue/Guia_Despliegue_Produccion.md` y el resumen de comandos en `Documentacion/Despliegue/Comandos_Rapidos_Despliegue.md`.

Cambios ya implementados:

- CORS configurable con `CORS_ALLOWED_ORIGINS`.
- Credenciales de base de datos y correo por variables de entorno (`DB_*`, `MAIL_*`).
- `FRONTEND_URL` para el enlace de recuperación de contraseña.
- Frontend preparado para el mismo dominio (`PROD_URL: ''` en `Frond/js/config.js`).
- Contraseñas con BCrypt y migración automática de las antiguas.
- Archivos listos en `deploy/`: systemd, Nginx, variables de entorno y respaldos.

Antes de abrir al público:

- Rotar la contraseña de aplicación de Gmail y la de la base de datos; las actuales están en el historial del repositorio.
- Crear un usuario de PostgreSQL distinto de `postgres`.
- Publicar solo el contenido de `Frond/` en `/var/www`; nunca `Invenplay.sql`.
- Configurar HTTPS, firewall y respaldos automáticos.
- Restringir los endpoints de la API; hoy `SecurityConfig` los deja públicos.
