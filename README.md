# InvenPlay

Página web para inventariado de tiendas.

## Datos del proveedor

InvenPlay se declara como obra de **Andrés Iván González Guerrero**, persona natural, C.C. **1077294332**, domicilio **Calle 12 #43-81-1, La Primavera, Colombia**, teléfono **+57 324 310 0882**, correo **andresivan0807@gmail.com**.

Los datos que aparecen en los documentos legales se actualizan en un solo archivo:

`Frond/js/legal-config.js`

Si la venta se hace mediante una empresa, cambia allí la razón social y el NIT.

## Documentos legales

Los tres documentos están en `Frond/` y comparten los datos del proveedor y la fecha de actualización:

- `Frond/Terminos.html`
- `Frond/Privacidad.html`
- `Frond/Cookies.html`
- `Frond/js/legal-config.js` (razón social, domicilio, correos y `fechaActualizacion`)

Antes de publicar o vender la aplicación:

1. Completa los datos reales del proveedor en `Frond/js/legal-config.js`.
2. Revisa con un abogado colombiano los documentos publicados.
3. Si cambias el contenido, actualiza `fechaActualizacion` en `legal-config.js` y sube `app.legal.version-terminos` y `app.legal.version-privacidad` en `Back/src/main/resources/application.properties`. Así las nuevas aceptaciones quedan registradas con la versión correcta.
4. Recuerda que los documentos deben reflejar el funcionamiento real: hoy cubren fotografías de productos (procesadas a WebP, sin original ni metadatos), pagos con Wompi, sesión en servidor, cookies y datos de créditos/fiados.

## Desarrollo local

- Backend: en `Back/`, define la contraseña de PostgreSQL y ejecuta `.\mvnw.cmd spring-boot:run`. Queda en `http://localhost:8080`.

  ```powershell
  $env:DB_PASSWORD = "tu_contrasena_local"
  .\mvnw.cmd spring-boot:run
  ```

  `DB_PASSWORD` no tiene valor por defecto en `application.properties`: si falta, la aplicación falla al arrancar en lugar de usar una credencial escrita en el repositorio. Opcionalmente puedes definir `DB_URL` y `DB_USERNAME`. Las pruebas usan la misma base: exporta `DB_PASSWORD` antes de `.\mvnw.cmd test`.

- Frontend: abre `Frond/Index.html` con Live Server (`http://127.0.0.1:5500`). Es la **página informativa de inicio** (qué hace InvenPlay, cómo funciona, funcionalidades, roles y preguntas); el **inicio de sesión** es `Frond/Inicio.html`. El backend también entrega las páginas en `http://localhost:8080`, pero en desarrollo los estilos y scripts se sirven con Live Server. Si prefieres las rutas limpias (`/`, `/inicio`, `/registro`, `/dashboard`…) en local, ejecuta `python deploy/dev-server.py Frond 5500`.

Los tres paneles comparten `Frond/css/shell.css` y `Frond/js/shell.js`. En escritorio el menú lateral queda como una barra de iconos de 84 px y se expande al pasar el cursor o al enfocar con el teclado; en móvil (≤900 px) funciona como panel deslizante con fondo oscuro, cierre con Escape o botón, bloqueo del scroll y foco atrapado. Si se agrega o cambia un enlace del menú, hay que replicarlo en `Dashboar-inicio.html`, `Dashboar-empresa.html` y `Dashboard-admin.html`.

`Frond/js/config.js` arma la URL de la API con el **mismo hostname** de la página. No mezcles `localhost` en la página con `127.0.0.1` en la API (o al revés): el navegador los trata como sitios distintos, no envía la cookie `XSRF-TOKEN` y el login falla con "Token CSRF inválido o ausente". Si la página ya viene del backend (puerto 8080 o el dominio de producción), se usan rutas relativas y no hay CORS de por medio. Los orígenes permitidos por defecto están en `app.cors.allowed-origins` (`application.properties`).

## Rutas y protección de páginas

Las páginas **no se publican como archivos sueltos**. El build de `Back/` copia los HTML de `Frond/` al jar, bajo `paginas/`, y `Controlador_Paginas` los entrega únicamente por estas rutas:

| Ruta | Acceso |
|---|---|
| `/` | Público. Página informativa de inicio (producto, cómo funciona, roles, preguntas) |
| `/inicio` | Público (inicio de sesión). Si ya hay sesión, redirige al panel |
| `/contacto`, `/terminos`, `/privacidad`, `/cookies` | Público |
| `/registro` | Público (crea cuenta de empresa) |
| `/recuperar` | Público (recuperación de contraseña) |
| `/dashboard` | Sesión con rol `Empleado` o `Vendedor` |
| `/empresa` | Sesión con rol `Empresa` |
| `/administracion` | Sesión con rol `Administrador` |

La comprobación la hace Spring Security **antes** de entregar el HTML. Un usuario sin sesión que abra `/dashboard` recibe una redirección al login (`/inicio`); una cuenta con rol equivocado recibe una redirección a su propio panel. Ya no existe `invenplay.com/dashboard.html`, `invenplay.com/Index.html` ni `invenplay.com/Inicio.html`: Nginx bloquea cualquier `.html` y los nombres antiguos redirigen 301 a la ruta limpia. El resto de rutas desconocidas también se rechaza.

Ventajas de este esquema:

- El HTML de un panel nunca se envía a quien no tiene permiso (antes solo se ocultaba con JavaScript).
- Los archivos `.sql`, `.env`, respaldos o documentación no son accesibles desde el navegador.
- Las URLs del navegador no exponen nombres internos de archivo.
- La sesión se revalida también al cargar una página privada, no solo al llamar a la API.

## Página de inicio informativa

`Frond/Index.html` es la portada pública (`/`). Explica qué hace InvenPlay, cómo funciona, las funcionalidades por módulo, **los planes mensuales vigentes**, los roles (empresa, local, vendedor y administrador), las condiciones de la membresía y una sección de preguntas frecuentes. El acceso y el registro quedan como llamadas a la acción hacia `/inicio` y `/registro`.

- Estilos en `Frond/css/home.css` y comportamiento en `Frond/js/home.js` (menú móvil, barra con sombra al desplazarse, planes desde `/api/planes` y cambio de enlaces `.html` a rutas limpias en producción).
- La sección **Planes** se pinta con los planes activos que administra la plataforma (`GET /api/planes`, público). Un plan marcado “En promoción” aparece con borde degradado, costura interior y el distintivo correspondiente.
- La vista previa del panel, los íconos y la gráfica son CSS y SVG en línea: no hay imágenes que mantener.
- El revelado al hacer scroll lo aporta `Frond/js/motion.js` con `[data-reveal]`, y todo el movimiento se apaga con `prefers-reduced-motion`.
- Si cambias un texto o una cifra de ejemplo (productos, ventas, caja), hazlo en `Index.html`; no hay datos reales en la portada.

## Empleados

Un empleado es una cuenta con rol `Empleado` asociada a **una sola** empresa (columna `usuarios.id_empresa`). Es el **local** de la empresa: cada local tiene su **propio inventario** (`inventario.id_empleado`) y registra sus **propias ventas** (`ventas.id_empleado`), y la empresa los consulta por separado desde su panel.

- Se crean y editan desde `Dashboard-admin.html` con rol `Empleado`: el formulario muestra el campo **Empresa** (obligatorio) y oculta el NIT.
- Un empleado no puede quedar sin empresa, ni asociarse a una cuenta que no sea de rol `Empresa`, ni a su propia cuenta. La relación es una sola columna, así que no puede pertenecer a dos empresas.
- Solo el administrador gestiona usuarios: `/api/admin/**` responde 403 a empresa y empleado.
- `GET /api/admin/empresas` lista las empresas con cuántos empleados tiene cada una (es lo que llena el desplegable del formulario).
- En el panel operativo, el empleado ve en la cabecera el nombre de la empresa a la que pertenece (además de los ajustes).
- El inventario del panel operativo es el de **su local**: puede buscarlo por nombre, código o categoría, ordenarlo por mayor o menor stock y filtrar stock bajo, agotados o disponibles.
- Cada producto tiene botones **Restar** y **Eliminar**. Antes de ejecutar el cambio se pide el **motivo** (mínimo 5 caracteres) y queda registrado en `movimientos_inventario` con fecha, local, producto, tipo y cantidad.
- Un empleado puede tener **varios vendedores**. El empleado ve en su historial y reportes las ventas de todos ellos; un vendedor solo ve las suyas.
- El empleado maneja la **caja física y digital** de su local y puede cobrar los fiados. Sus vendedores venden contra esa misma caja.
- Un empleado con vendedores asociados no puede cambiar de rol ni eliminarse hasta reasignarlos o eliminarlos.
- La cuenta de empresa ya **no vende ni guarda productos**: solo consulta el panel de locales.

## Vendedores

La jerarquía de cuentas es **Empresa → Empleado (local) → Vendedor**:

- Una empresa puede tener **varios empleados**.
- Un empleado pertenece a **una sola empresa** (`usuarios.id_empresa`).
- Un empleado puede tener **varios vendedores**.
- Un vendedor pertenece a **un solo empleado** (`usuarios.id_empleado`) y hereda de él la empresa, el NIT y la suscripción.

Un vendedor se crea y edita desde `Dashboard-admin.html` eligiendo **Empresa** y **Empleado** (el formulario muestra los dos campos y oculta el NIT). No puede quedar sin empleado.

Qué puede hacer un vendedor:

- **Vender** los productos del inventario de **su empleado** (no los de otro local de la empresa).
- Consultar **sus propios reportes** y su historial de ventas.
- **No puede** crear productos, reponer stock, restar unidades ni eliminar productos. El servidor rechaza `POST /api/inventario/**` con `403` (código `ACCESO_DENEGADO`); el controlador devuelve además `SOLO_VENTAS` como segunda barrera.

Cómo se registran los datos:

- `inventario.id_empleado` sigue siendo el **local dueño del inventario** (el empleado).
- `ventas.id_empleado` es el **local** (empleado) dentro del cual cuenta la venta.
- `ventas.id_vendedor` es la **cuenta que vendió**: el empleado o uno de sus vendedores.
- Así, el empleado ve en su historial y reportes **sus ventas y las de sus vendedores**, el vendedor solo las suyas y la empresa todas. En el panel de empresa las ventas de los vendedores se suman al local de su empleado.
- Las ventas y los fiados de los vendedores entran a la **caja del empleado** del que dependen. El vendedor ve sus propios fiados pero **no puede cobrarlos** ni mover la caja.

El rol se agrega con `deploy/migraciones-produccion/07-rol-vendedor.sql` y la jerarquía con `deploy/migraciones-produccion/08-jerarquia-vendedor.sql` (ambos idempotentes). Sin el segundo script los vendedores no tienen empleado asignado y no pueden iniciar sesión.

## Administrador

La cuenta de administrador **no usa el dashboard operativo**: no tiene ventas ni inventario. Al iniciar sesión entra directamente a `/administracion`, donde gestiona usuarios, empresas, roles, estados y suscripciones. `GET /dashboard` responde con una redirección a `/administracion` y el enlace “Volver al dashboard” ya no existe en su panel.

## Caja de los locales

Cada local (empleado) tiene una **caja separada en dinero físico y digital**:

- Al registrar una venta se elige la forma de pago: **Efectivo** (entra a la caja física), **Digital** (caja digital) o **Fiar**.
- El pago de un fiado entra a la caja física o digital según cómo se cobre.
- El empleado puede registrar **ingresos** o **retiros** manuales con una descripción; el saldo es la suma de los movimientos.
- Un **retiro nunca puede superar el saldo disponible del medio elegido** (físico o digital). La caja no puede quedar en negativo; el formulario muestra el disponible y el servidor rechaza el retiro aunque se intente por API.
- El vendedor no tiene caja propia: sus ventas entran a la caja del empleado del que depende. Solo el empleado puede mover la caja de su local.
- La empresa ve la **caja física y digital de cada local** en el resumen por local y en sus tarjetas.

Endpoints: `GET /api/caja/{empresa}` (empleado: la suya; empresa: `?idEmpleado=`) y `POST /api/caja/movimiento` (solo empleado).

## Cierre de caja

La caja trabaja por **sesiones**:

- **Abrir caja** guarda el fondo inicial físico y digital. Si el local ya tenía movimientos, la migración crea una sesión abierta para no perder el saldo.
- Durante la sesión se acumulan ventas, pagos de fiados, ingresos y retiros.
- **Cerrar caja** muestra el esperado de cada medio, pide el **contado físico y digital**, calcula la diferencia y guarda una nota. La caja queda cerrada.
- Si después se registra una venta o un cobro sin abrir manualmente, se crea una nueva sesión tomando como fondo el **último conteo cerrado**. También se puede abrir con un fondo distinto.
- El cierre no modifica ventas ni inventario: la diferencia queda registrada para auditoría.

El apartado **Cierres** (empleado y empresa) compara los cierres del periodo:

- Cierres realizados, faltante físico, sobrante físico y diferencia neta.
- Tabla por cierre: fecha, local, apertura, cierre, esperado/contado/diferencia física y digital, y notas.
- **Reporte PDF** comparativo (`GET /api/caja/{empresa}/cierres/pdf`), con filtros de 7/30/90 días y, para la empresa, por local.

## Créditos (fiados)

En la interfaz los fiados se llaman **créditos**: el código, la API (`/api/fiados`) y la base de datos (`fiados`, columnas `deudor_*`) conservan el nombre técnico.

En **Ventas** se puede elegir **Fiar**: la venta descuenta el inventario pero no entra a la caja. Se piden los datos de quien pide el fiado:

- Nombre del deudor (obligatorio), documento, teléfono, nota y fecha límite de pago.
- La venta queda en estado `PENDIENTE` y se crea una deuda en `fiados`.
- El **empleado** ve los fiados de su local (incluidos los de sus vendedores); el **vendedor** solo los que él registró.
- La **empresa** tiene su propio apartado de **Créditos** con búsqueda, filtros por local/estado y orden, y puede **cobrar** la deuda desde el botón de cada fila.
- El cobro abre una ventana donde se elige **por dónde paga** (físico o digital) y **cuánto paga**. Se puede cobrar todo o un **abono parcial**; el fiado muestra el abonado y el saldo pendiente.
- Al completar el saldo, el fiado pasa a `PAGADO`, la venta a `PAGADA` y cada abono entra a la caja del local en el medio elegido.
- La empresa puede descargar un **reporte PDF de fiados** (`GET /api/fiados/{empresa}/pdf`) filtrado por local y estado. El empleado también puede generarlo desde su panel.

El rol `Vendedor` no puede cobrar créditos: solo vender y consultar los suyos.

## Recibo de venta

En el historial de **Ventas**, el botón **Ver recibo** abre una ventana con el recibo de esa venta:

- Nombre de la empresa y **NIT**.
- Número de recibo, fecha y hora.
- **Local** y **quién vendió**.
- Forma de pago y estado (pagada o pendiente).
- Productos vendidos con cantidad, precio unitario y subtotal.
- Total y la nota de que es un **documento no fiscal**.

El recibo se arma en el navegador con los datos de la venta y de la sesión; no crea archivos ni registros adicionales.

- **Descargar PDF** genera un PDF tamaño tirilla de **80 mm** en `GET /api/ventas/{id}/recibo.pdf`.
- **Imprimir** usa el diálogo del navegador y el CSS de impresión: solo sale el recibo, sin la interfaz.
- Para impresoras térmicas de 58/80 mm funciona si el equipo las tiene instaladas como impresora del sistema (USB, red o Bluetooth con su driver). En un **datáfono cerrado** no se puede imprimir desde la web; en un **datáfono Android** depende de que el servicio de impresión exponga la impresora interna. Impresión directa por Bluetooth/USB/red requeriría una app nativa o integración ESC/POS aparte.

## Reporte de ventas

Al cambiar entre 7, 30 y 90 días el reporte se actualiza con una transición corta en lugar de repintar todo de golpe. Así se evita el “pantallazo” que mostraba el cambio de cifras y gráficas frente al cliente.

Los reportes de **ventas**, **créditos** y **cierres de caja** se pueden descargar en **PDF** o **Excel (.xlsx)**; en los botones de cada reporte aparecen las dos opciones. El PDF de créditos es horizontal y ajusta el texto de cada celda para mostrar completos el cliente, documento, teléfono, local, vendedor, montos, abonos, saldo y nota. En Excel, la primera hoja lleva el detalle completo con título y metadatos separados, y el resumen va en una hoja aparte.

En **Reportes** también hay un bloque de **Reporte diario**: se elige una fecha y se descarga el detalle de ese día en **PDF** o **Excel**. Incluye ventas, ingresos, ganancia, ticket promedio, unidades, productos y categorías del día.

## Inicio de sesión

La página es `Frond/Inicio.html` y se publica en `/inicio`. Enlaza de vuelta a la portada informativa (`/`), a `Terminos.html` y a `Registro.html`.

El login solo pide **correo y contraseña**. El rol y el panel de destino se toman de la base de datos; ya no hay que elegir el rol en el formulario.

Una cuenta puede tener **varias sesiones abiertas a la vez** (varios dispositivos o pestañas): el segundo inicio de sesión ya no se bloquea ni responde `409 SESION_ACTIVA`. El administrador sigue viendo quién está en línea y puede cerrar sus sesiones desde el panel.

**Volver atrás cierra la sesión:** si en una página privada se usa el botón “atrás” del navegador, la aplicación cierra la sesión en el servidor y vuelve al login. Lo mismo ocurre si el navegador restaura la página desde su caché (atrás/adelante).

**Cierre por inactividad del dashboard:** mientras una página privada está visible envía un latido cada 10 segundos (`POST /api/auth/latido`). Si el dashboard deja de estar activo (pestaña cerrada, en segundo plano o fuera de la aplicación) durante **5 minutos**, la sesión se cierra y hay que volver a entrar. Mientras el dashboard está abierto y visible, el latido mantiene la sesión viva; el servidor también tiene **5 minutos** de respaldo.

El registro se apoya en el `SessionRegistry` de Spring Security y se limpia al cerrar sesión o al caducar.

## Panel de administración

- **La cuenta de administrador está protegida**: no se puede editar, cambiar de rol o estado, ajustar su suscripción ni eliminar desde el panel, y tampoco se pueden crear más administradores desde ahí (si algún día hiciera falta, se crea por SQL).
- En la lista de usuarios, cada cuenta con sesión abierta muestra **“● En línea”** y el botón de **cerrar sesión activa**. Al usarlo, el usuario queda desconectado en su siguiente petición y puede volver a entrar normalmente.
- El administrador no puede cerrar su propia sesión desde el panel (para eso está el botón de Cerrar sesión).

### Contraseñas

Todas las altas (registro, panel, locales y vendedores) y el cambio de contraseña usan la misma regla (`PoliticaContrasena`):

- Entre 8 y 72 caracteres.
- Al menos **una letra y un número**: `12345678` ya no se acepta.
- Sin espacios.
- En el registro, no puede ser igual al correo.

El navegador valida lo mismo antes de enviar (`contrasenaValida` en los JS) y el servidor lo vuelve a comprobar.

### Inactivar cuentas

La acción de la papelera en **Administración → Usuarios** ya **no borra**: inactiva la cuenta.

- Pasa a estado `Inactivo`, se cierran sus sesiones y no puede volver a entrar.
- Desaparece de la lista; con la casilla **Mostrar inactivas** vuelve a aparecer para reactivarla con el cambio de estado.
- No se borra nada: ventas, inventario, caja, fiados y pagos se conservan.
- La cuenta de administrador sigue protegida y el administrador no puede inactivarse a sí mismo.

Para limpiar cuentas de prueba o duplicadas hay una segunda acción, **Eliminar definitivamente** (icono de papelera), que sí borra la fila de la base y pide **dos confirmaciones**.

- No deja borrar la cuenta de administrador ni la propia.
- Borra la cuenta **con todo y sus ventas**: las ventas se eliminan explícitamente antes de la fila del usuario, así que una cuenta con una o muchas ventas ya no bloquea la operación.
- Una empresa se lleva sus locales y sus vendedores, incluso si algún vendedor quedó suelto sin local; no hay que vaciar la jerarquía a mano.
- Caja, créditos, devoluciones, venta_detalle, movimientos de inventario, licencias, pagos, aceptaciones y recuperaciones se borran explícitamente, **sin depender de que las claves foráneas estén en cascada**. Esto es necesario porque las migraciones 09 y 11 dejan caja y fiados con `ON DELETE RESTRICT`; con esa regla el borrado fallaba con "la cuenta tiene datos asociados".
- Las **fotografías** de los productos se eliminan del disco cuando la transacción confirma.
- No se puede deshacer.

## Panel Empresa

`Frond/Dashboar-empresa.html` es el panel de consulta de la cuenta con rol `Empresa`. Estilos en `Frond/css/empresa.css` y lógica en `Frond/js/empresa.js`.

Es un panel **solo de consulta**: la empresa no vende, no registra productos y no ve un inventario mezclado. Trabaja por **locales** (sus empleados):

- **Dashboard**: número de locales, productos y stock bajo en total, ventas de los últimos 30 días, **ganancia neta** y una **gráfica de ventas por local** para ver cuál vendió más. La cabecera muestra el **tiempo restante de la suscripción**.
- **Resumen por local**: una fila por local con productos, stock, stock bajo, **caja física**, **caja digital**, ventas de 30 días y **ganancia de 30 días**; el botón **Ver inventario** abre el inventario de ese local.
- **Créditos**: deudas de todos los locales, con filtros por local y estado, cobro en físico/digital y **reporte PDF** aparte.
- **Locales**: tarjetas por empleado con su inventario y sus ventas; el inventario de cada local se consulta en un modal con búsqueda.
- **Ventas**: todas las ventas de los locales (o de uno concreto), con filtros de 7/30/90 días y por local, total vendido, **ganancia neta**, cantidad de ventas, ticket promedio y la ganancia de cada venta. Endpoint `GET /api/empresa/ventas`. Si la venta la hizo un vendedor, la fila muestra el local y “Vendió: …”.
- **Configuración**: nombre y correo (se guardan en `/api/auth/perfil`), cambio de contraseña, estado de la suscripción y **temas de color**: clásico, océano, bosque, atardecer, lavanda y los temas planos **Claro**, **Grafito** y **Menta** (sin degradados).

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

El registro público crea **solo cuentas de empresa**. Empleados y vendedores se siguen creando desde `Dashboard-admin.html` con la cuenta de administrador.

- Página: `/registro` (público). Enlace “Crear cuenta” en el inicio de sesión.
- Endpoint: `POST /api/registro`.
- Pide nombre de la empresa, NIT, correo, contraseña y dos aceptaciones: términos y tratamiento de datos. El teléfono es opcional; el NIT es obligatorio y único.
- Al crear la cuenta **deja la sesión iniciada** y entra directo a `/empresa`.
- Si `app.registro.dias-prueba` es mayor que 0, la cuenta nace con esos días de suscripción (**7 por defecto**). Con `0` nace sin suscripción y debe comprar de una vez. Se cambia con `REGISTRO_DIAS_PRUEBA`.
- Guarda la aceptación legal en `aceptaciones_legales` con la versión de los documentos (`app.legal.version-*`), la IP y el agente del navegador.
- Límite antiabuso: **5 registros por IP por hora**, en memoria (`RegistroLimiteServicio`).
- Validaciones en el servidor: nombre de 3 a 120 caracteres, correo válido y único, teléfono y NIT con formato, contraseña de 8 a 72 caracteres distinta del correo, y las dos aceptaciones obligatorias.

No hay correo de verificación: la cuenta queda activa de inmediato y la contraseña se restablece por WhatsApp, igual que antes.

### Recuperación de contraseña

En el login, **"¿Olvidaste tu contraseña?"** lleva a `/recuperar` (o `Recuperar.html` con Live Server).

- Se pide el correo y se envía un **código de 6 dígitos** por Gmail.
- El código se guarda **con hash** en `recuperacion_contrasena`, vence a los **15 minutos**, es de un solo uso y admite **5 intentos**.
- La respuesta es siempre la misma ("si el correo está registrado...") para no revelar qué cuentas existen.
- Límites: 5 códigos por correo por hora y 10 por IP por hora.
- Al cambiarla se cierran todas las sesiones abiertas y se aplica la misma política de contraseñas.

Configuración del correo (nunca en el repositorio):

```
MAIL_USERNAME=invenplay@gmail.com
MAIL_PASSWORD=<contraseña de aplicación de Gmail>
MAIL_REMITENTE=InvenPlay <invenplay@gmail.com>
RECUPERACION_MINUTOS=15
```

Sin `MAIL_PASSWORD` la aplicación arranca igual, pero el endpoint responde 503 con un mensaje claro.

### Primer local y primer vendedor

Una empresa recién registrada no tiene locales. En su panel, la pestaña **Locales** le ofrece el paso a paso:

1. **Crear mi primer local** (rol `Empleado`): nombre, correo, teléfono y contraseña. Ese usuario atiende el local y tendrá su propio inventario, caja y ventas.
2. **Crear el primer vendedor** (rol `Vendedor`) de ese local: mismo formulario, asociado al local.

Reglas:

- Solo cuando la **membresía está vigente**. Si venció, la tarjeta lleva a la pestaña Suscripción.
- **Locales**: la membresía incluye **1 local**. Cada paquete de locales comprado suma cupos (`usuarios.locales_extra`) y la empresa puede crear un local por cupo. Sin cupos, el botón queda bloqueado y hay que comprar.
- **Vendedores**: dentro de cada local la empresa puede crear **los que quiera**, sin límite, y **quitar** los que ya no estén (se inactivan: pierden el acceso, desaparecen de la lista y conservan sus ventas y fiados).
- El vendedor hereda empresa, NIT y suscripción; no se le piden.
- Endpoints: `GET /api/empresa/equipo`, `POST /api/empresa/equipo/local` y `POST /api/empresa/equipo/locales/{idLocal}/vendedor`, todos solo para el rol `Empresa` y acotados a la empresa de la sesión.

### Locales adicionales

La membresía incluye **1 local**. Los locales extra se compran como **licencia mensual** (30 días por defecto):

- Se administran en **Administración → Membresías → Locales adicionales** (`/api/admin/planes-local`): locales, **días** y precio. De arranque: **1 local por $10.000**, 3 por $27.000 y 5 por $40.000, todos a 30 días.
- La empresa los compra en **Locales → Comprar local**; el pago usa el mismo checkout de Wompi (`POST /api/pagos/orden` con `{"idPlan": N, "tipo": "LOCALES"}`).
- Al aprobarse el pago se crea una fila en `licencias_local` con `fecha_fin = hoy + días del paquete`.
- La empresa puede crear locales mientras `locales usados < 1 + licencias vigentes`.
- Al vencer una licencia, los locales que ya no cubre se **inactivan**: se conserva activo el primero (el que incluye la membresía) y los demás pierden el acceso, igual que sus vendedores. La tarea `SincronizacionLocalesServicio` lo revisa cada minuto y el panel también sincroniza al abrirse. La membresía sigue siendo la que habilita el acceso general.
- Al **volver a comprar** licencias, esos locales se **reactivan en orden** (del más antiguo al más nuevo) hasta llenar los cupos. Los que el administrador desactivó a mano no se tocan: para eso existe `usuarios.bloqueado_por_licencia`.

## Contacto por WhatsApp

La atención es por **WhatsApp: +57 324 310 0882**.

- `Contacto.html` es la página de contacto con el botón directo a `wa.me/573243100882` y un mensaje inicial.
- El enlace está en el inicio de sesión (“¿Olvidaste tu contraseña o necesitas ayuda?”) y en el menú lateral de los paneles (“Soporte”).
- La aplicación **no envía correos**: no hay SMTP, ni recuperación por correo, ni formulario de contacto por correo. Si un usuario olvida su contraseña, escribe por WhatsApp y el administrador la restablece desde el panel de usuarios.

## Suscripciones y pagos con Wompi

La empresa renueva su suscripción sola: elige un paquete de días en la pestaña **Suscripción** de su panel y paga en Wompi con **PSE**, Nequi o tarjeta. Los días se suman en el momento en que la pasarela aprueba el pago.

Cómo funciona:

1. `GET /api/pagos/planes` devuelve los paquetes activos.
2. `POST /api/pagos/orden` recibe **solo el id del plan**. El servidor toma los días y el precio de `planes_suscripcion`, crea la orden con una referencia única y devuelve la URL del Web Checkout **firmada** con el secreto de integridad. El navegador nunca decide el monto.
3. Wompi cobra y envía el evento `transaction.updated` a `POST /api/pagos/wompi/eventos`. El servidor valida la firma SHA-256, bloquea la fila del pago y suma los días **una sola vez** (los reintentos de Wompi son idempotentes).
4. Al volver, el panel consulta `GET /api/pagos/estado/{referencia}`. Si el evento no ha llegado y hay llave privada configurada, se concilia contra la API de Wompi.

Reglas:

- Si la suscripción sigue vigente, los días se suman al final; si venció, se cuentan desde el momento del pago (igual que el ajuste manual del administrador).
- La compra está disponible **aunque la suscripción esté vencida**: `/api/pagos/**` no pasa por el interceptor de suscripción.
- Solo la cuenta `Empresa` compra. Empleados y vendedores heredan la suscripción y no pueden pagar.
- PSE es un débito puntual: no hay cobro automático ni tokenización. Cada renovación es una compra nueva.

Los precios se editan en **Administración → Planes y pagos** (`/api/admin/planes`), sin volver a compilar. El campo "IVA incluido (%)" es informativo: el precio del plan **ya incluye** ese IVA; no se suma al total. Los pagos ya hechos conservan sus días y su valor.

Cada plan tiene además la casilla **“En promoción”**. Al activarla, la tarjeta se resalta con un borde degradado, una costura interior y el distintivo **“En promoción”** en la página de inicio, en la pestaña de suscripción de la empresa y en la lista de la administración. La marca se guarda en `planes_suscripcion.promocion` (ver `deploy/migraciones-produccion/19-planes-promocion.sql`).

La página de inicio muestra los planes activos sin exigir sesión:

- `GET /api/planes` es **público** y devuelve `{ success, planes }` con los planes activos (`idPlan`, `dias`, `precio`, `precioDia`, `ivaPorcentaje`, `descripcion`, `etiqueta`, `promocion`, `orden`). No expone empresas, pagos ni llaves de Wompi.
- `Frond/js/home.js` pide ese endpoint al cargar la portada, pinta las tarjetas y, si la API no responde, deja un mensaje con enlace a WhatsApp en lugar de precios desactualizados.

Configuración (variables de entorno; ver `deploy/invenplay.env.example`):

| Variable | Para qué |
|---|---|
| `WOMPI_PUBLIC_KEY` | llave pública del comercio |
| `WOMPI_INTEGRITY_SECRET` | firma la URL del checkout |
| `WOMPI_EVENTS_SECRET` | valida los eventos del webhook |
| `WOMPI_PRIVATE_KEY` | conciliar transacciones por API (opcional) |
| `WOMPI_API_URL` | `https://sandbox.wompi.co/v1` o `https://production.wompi.co/v1` |
| `PAGOS_URL_RETORNO` | a dónde vuelve el cliente (`https://invenplay.com/empresa`) |

### Sistema visual

Además del CSS de cada pantalla hay una capa de acabado que se carga en todas las páginas públicas y paneles:

- `Frond/css/craft.css`: tokens de movimiento (120-480 ms con curvas propias), radios y sombras en tres niveles, foco visible único, tipografía con `text-wrap: balance`, cifras tabulares para el dinero, hover contenido en tarjetas, entrada de modales y toasts, esqueletos de carga, transición entre páginas (`@view-transition`) y apagado total con `prefers-reduced-motion`.
- `Frond/js/motion.js`: revela los bloques con `[data-reveal]` al entrar en pantalla (con retardo escalonado), cuenta los indicadores hacia su valor y expone `window.Craft` (`revelar`, `cifras`) para las vistas que pintan por JS. Si GSAP está cargado usa su easing; si no, cae a `requestAnimationFrame` y CSS.
- GSAP 3 se carga por CDN con `defer` en las seis páginas.

La pantalla de acceso dejó el degradado arcoíris animado y usa una sola luz de marca (`body:has(.login-container)`, para no tocar los paneles).

## Panel de administración

La administración tiene cuatro vistas (menú lateral): **Usuarios**, **Membresías**, **Pagos** y **Llaves Wompi**.

- **Membresías**: tarjetas con los planes activos e inactivos, con "Nuevo plan" y atajos de 1 mes / 3 meses / 6 meses / 1 año. Mientras se escribe el precio muestra el valor por día y cuánto ahorra frente al plan mensual. IVA y orden quedan en "Opciones avanzadas" para no estorbar. El interruptor **“En promoción”** resalta la tarjeta con borde especial y el distintivo, y se guarda con el plan.
- **Pagos**: filtros por estado, por empresa (nombre, correo, NIT o referencia) y por periodo (7/30/90 días, un año o todo), con resumen de lo cobrado y lo pendiente.
- **Llaves Wompi**: ambiente, llave pública, secreto de integridad, secreto de eventos, llave privada, URL de retorno y vigencia del checkout.

Las llaves se pueden cargar desde ese panel, sin editar archivos en el servidor:

- Se guardan **cifradas** (AES-GCM) con una clave derivada de `DB_PASSWORD`, así que un respaldo de la base por sí solo no las expone.
- Al navegador solo llegan enmascaradas (`pub_test_…4f2a`); los secretos nunca se devuelven completos.
- Lo guardado en el panel tiene prioridad; si un campo está vacío ahí, se usa la variable de entorno. "Quitar y usar variables de entorno" borra la fila y vuelve al `.env`.
- El cambio aplica al instante, sin reiniciar.
- Si cambias `DB_PASSWORD`, las llaves guardadas dejan de poder descifrarse: el panel lo avisa y hay que volver a guardarlas.

En el dashboard de comercios de Wompi se registra la URL de eventos:

- Pruebas: `https://tu-dominio-de-pruebas/api/pagos/wompi/eventos`
- Producción: `https://invenplay.com/api/pagos/wompi/eventos`

Sin llaves la aplicación arranca igual: los paquetes aparecen deshabilitados y el panel avisa que el pago en línea no está habilitado.

Requisitos de la cuenta Wompi (persona natural): RUT en PDF original de la DIAN y cuenta Bancolombia o Nequi a tu nombre; no piden cámara de comercio. La comisión del plan Agregador es **2,65% + $700 + IVA** por transacción aprobada y el dinero llega el siguiente día hábil.

Pendientes legales y contables (no los resuelve el código):

- **Facturación electrónica DIAN**: obligatoria si eres responsable de IVA o si superas 3.500 UVT al año. Wompi factura su comisión, no tu venta.
- **IVA**: confirmar con el contador si los precios van con IVA incluido y a qué tarifa.
- **Ley 1480 de 2011**: precio total visible, derecho de retracto y reversión del pago (5 días hábiles). Los Términos ya describen el proceso de pago y reembolsos, pero falta definir y publicar la política comercial de retracto si se vende a consumidores.
- **Ley 1581 de 2012**: autorización de tratamiento de datos y mención de los terceros que tratan datos (Wompi, hosting, correo). Ya está incluida en `Privacidad.html`; revisar el texto con el abogado y evaluar la inscripción en el RNBD.
- **Datos del proveedor**: los documentos usan datos genéricos en `legal-config.js`. Para una identificación plena deben publicarse el nombre o razón social, NIT/C.C., domicilio y correo reales.

Prueba de la criptografía de la integración:

```powershell
cd Back
.\mvnw.cmd test -Dtest=WompiServicioTest
```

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
- Si restauras el respaldo `Invenplay.sql` en una base nueva, ejecuta después `Back/sql/ventas.sql` para agregar `ventas.id_empleado` (el respaldo puede ser anterior a la separación empresa/local).

Importante:

- El archivo contiene datos reales. No lo publiques, no lo envíes a clientes y no lo subas a repositorios públicos.
- Está en `.gitignore` por esa razón.
- Antes de vender o entregar el software, genera un respaldo limpio sin datos personales o anonimiza la información.
- Los scripts incrementales de `Back/sql/` siguen siendo útiles para actualizar una base existente.
- Si la base es anterior a la sesión con empleados, aplica una vez `deploy/migracion-sesion-empleados.sql`. Sin la columna `usuarios.id_empresa` el inicio de sesión responde error 500, porque la entidad `Usuario` y la consulta de acceso ya la usan.
- Si la base es anterior al inventario por local, aplica `deploy/migracion-inventario-locales.sql`: agrega `inventario.id_empleado`, cambia las restricciones de unicidad a `(empresa, local, código)` y asigna los productos existentes al primer empleado de cada empresa.
- Si la base es anterior a los ajustes de inventario, aplica `deploy/migracion-inventario-movimientos.sql` para crear `movimientos_inventario` (motivo, tipo, cantidad y fecha de cada resta o eliminación).
- Si la base del servidor no coincide con la de desarrollo (le falta `ventas.id_empleado`, `movimientos_inventario` o las FK están en `RESTRICT`), aplica `deploy/migraciones-produccion/06-alinear-esquema-local.sql`. Agrega la columna del local en `ventas` y deja el esquema idéntico al que usan las entidades.
- Para habilitar el rol `Vendedor`, aplica `deploy/migraciones-produccion/07-rol-vendedor.sql`. Es idempotente y solo agrega la fila del rol al catálogo; no modifica usuarios existentes.
- Para la jerarquía Empresa → Empleado → Vendedor, aplica `deploy/migraciones-produccion/08-jerarquia-vendedor.sql`. Agrega `usuarios.id_empleado` y `ventas.id_vendedor`, asigna un empleado a los vendedores existentes y reubica sus ventas dentro de ese local. Es idempotente.
- Para la caja y los fiados, aplica `deploy/migraciones-produccion/09-caja-fiados.sql`. Agrega `ventas.metodo_pago`, `ventas.estado_pago`, la tabla `caja_movimientos` y la tabla `fiados`. Es idempotente.
- Para permitir abonos parciales en los fiados, aplica `deploy/migraciones-produccion/10-fiados-abonos.sql`. Agrega `fiados.monto_pagado` y completa los fiados que ya estaban pagados. Es idempotente.
- Para el cierre de caja por sesiones, aplica `deploy/migraciones-produccion/11-cierre-caja.sql`. Crea `caja_sesiones`, asocia los movimientos existentes a una sesión abierta y agrega el índice de una sola caja abierta por local. Es idempotente.
- Para los pagos de suscripción con Wompi, aplica `deploy/migraciones-produccion/13-pagos-wompi.sql`. Crea `planes_suscripcion` y `pagos_suscripcion` y carga los paquetes de arranque (30/90/180/365 días con 50.000 y 500.000 de referencia). Ajusta los precios desde el panel de administración. Es idempotente.
- Para cargar las llaves de Wompi desde el panel, aplica `deploy/migraciones-produccion/14-configuracion-pagos.sql`. Crea `configuracion_pagos`; sin fila, la aplicación sigue usando las variables de entorno. Es idempotente.
- Para vender locales adicionales, aplica `deploy/migraciones-produccion/15-locales-planes.sql`. Agrega `usuarios.locales_extra`, las columnas `tipo`/`locales`/`id_plan_local` en `pagos_suscripcion` y crea `planes_local` con los paquetes de arranque. Es idempotente.
- Para que los locales sean mensuales, aplica `deploy/migraciones-produccion/16-locales-mensuales.sql`. Agrega `planes_local.dias`, crea `licencias_local` y convierte los cupos existentes en una licencia de 30 días. Es idempotente.
- Para reactivar locales al recomprar, aplica `deploy/migraciones-produccion/17-locales-reactivacion.sql`. Agrega `usuarios.bloqueado_por_licencia`, que distingue un local bloqueado por vencimiento de uno desactivado por el administrador. Es idempotente.
- Para la recuperación de contraseña, aplica `deploy/migraciones-produccion/18-recuperacion-contrasena.sql`. Crea `recuperacion_contrasena` (códigos con hash, vencimiento e intentos). Es idempotente.
- Para guardar la fotografía optimizada de cada producto, aplica `deploy/migraciones-produccion/20-imagen-producto.sql`. Agrega `inventario.imagen_ruta` (ruta relativa del WebP, nullable). Es idempotente y no modifica los productos existentes.

## Fotografías de producto

Antes de este cambio el inventario **no tenía fotografías**: la tabla `inventario` no guardaba ninguna imagen y ningún formulario permitía subirlas. Ahora el usuario elige una foto en el formulario del local y el servidor la optimiza.

### Qué hace el servidor con la imagen

1. Comprueba el tamaño (15 MB) y el **contenido real** del archivo por su firma de bytes, no por la extensión ni por el `Content-Type`.
2. Verifica que el archivo no esté truncado (JPEG termina en `FF D9`, PNG en `IEND`, WebP declara su tamaño en la cabecera RIFF).
3. Lee solo la cabecera para conocer las dimensiones y rechaza más de 40 megapíxeles antes de reservar memoria.
4. Decodifica con submuestreo (nunca a resolución completa una foto enorme).
5. Corrige la orientación EXIF (fotos tomadas en vertical con el móvil).
6. Redimensiona a 800×800 como máximo manteniendo la proporción y **sin ampliar** las fotos pequeñas.
7. Codifica en **WebP real** con calidad 0.78, conservando la transparencia.

El nombre original del archivo no se usa nunca y no se aceptan rutas del cliente. El archivo original no se guarda en ningún momento.

### Dónde se guardan

```text
/var/lib/invenplay/imagenes/
    <id_empresa>/<id_local>/<32 hex>.webp
```

- Un directorio por empresa y por local, generado por el servidor.
- Nombre aleatorio (`UUID`), permisos 640 y carpetas 750.
- En PostgreSQL solo se guarda la ruta relativa, por ejemplo `7/21/9f8e...c1.webp`, en `inventario.imagen_ruta`. Nunca se guarda la imagen ni su Base64.
- Las fotografías **no** se publican como archivos estáticos: se sirven por `GET /api/imagenes/producto/{id}`, que comprueba la sesión y que el producto pertenezca a la empresa (y al local) del usuario.

### Configuración (variables de entorno)

| Variable | Valor inicial | Para qué |
|---|---|---|
| `IMAGENES_DIRECTORIO` | `/var/lib/invenplay/imagenes` | Carpeta persistente de los WebP |
| `IMAGENES_MAX_SUBIDA` | `15MB` | Límite de Spring por archivo |
| `IMAGENES_MAX_PETICION` | `20MB` | Límite de Spring por petición |
| `IMAGENES_MAX_BYTES` | `15728640` | Límite real comprobado antes de decodificar |
| `IMAGENES_ANCHO_MAX` / `IMAGENES_ALTO_MAX` | `800` / `800` | Tamaño máximo final en píxeles |
| `IMAGENES_CALIDAD` | `0.78` | Calidad WebP (0 a 1) |
| `IMAGENES_MAX_PIXELES` | `40000000` | Megapíxeles de entrada permitidos |
| `IMAGENES_CONCURRENCIA` | `2` | Fotografías procesadas en paralelo |

`deploy/nginx-invenplay.conf` sube `client_max_body_size` a `16m` para que Nginx no corte una subida de 15 MB antes de que Spring pueda responder. `deploy/invenplay.service` usa `StateDirectory=invenplay` (crea `/var/lib/invenplay` con el usuario del servicio) y añade `--enable-native-access=ALL-UNNAMED`, necesario para que `webp-imageio` cargue su librería nativa en las versiones nuevas de Java.

### Cómo comprobar que funciona en el VPS

```bash
# 1. El codificador WebP cargó al arrancar (busca "Codificador WebP disponible")
journalctl -u invenplay -n 200 --no-pager | grep -i webp

# 2. Los archivos son WebP de verdad (no JPEG/PNG renombrados)
find /var/lib/invenplay/imagenes -name '*.webp' -print0 \
  | xargs -0 file | grep -v 'RIFF (little-endian) data, Web/P image' || echo "Todos son WebP"

# 3. Espacio que ocupan las fotografías
du -sh /var/lib/invenplay/imagenes

# 4. Productos con y sin fotografía
psql -U invenplay -d invenplay -c \
  "SELECT count(*) FILTER (WHERE imagen_ruta IS NOT NULL) AS con_foto,
          count(*) FILTER (WHERE imagen_ruta IS NULL) AS sin_foto
     FROM inventario;"
```

### Cómo medir el ahorro

Cada respuesta de subida incluye `imagenOptimizada` con `bytesOriginales`, `bytesFinales`, `formato` y `ahorroPorcentaje`; el mensaje del formulario lo muestra (por ejemplo `2,4 MB → 96 KB (96 % menos)`). Para medirlo en el servidor, compara la suma de los WebP guardados con lo que ocupaban los originales que subieron los usuarios (el original no se conserva, pero puedes repetir la prueba con una muestra: sube la misma foto antes y después del cambio, o usa `ls -l` sobre una copia de los archivos de prueba).

```bash
# Tamaño total y media por archivo
find /var/lib/invenplay/imagenes -name '*.webp' -printf '%s\n' \
  | awk '{s+=$1; n++} END {printf "archivos=%d total=%.1f MB media=%.0f KB\n", n, s/1048576, s/n/1024}'
```

### Solución de problemas

- **El inventario muestra “No se pudo conectar con el servidor”**: casi siempre es la migración pendiente. Sin `inventario.imagen_ruta` la consulta falla con un error 500 y el frontend lo interpreta como falta de conexión. Aplica `deploy/migraciones-produccion/20-imagen-producto.sql` y reinicia el backend. Si la columna ya existe, revisa el log del backend para ver el error real.
- **“El servidor no pudo cargar el inventario (HTTP 500)”**: el mensaje ahora incluye el código HTTP; busca la excepción en el log del backend (por ejemplo, una migración que falta).
- **“El servidor no tiene disponible el codificador WebP”**: la librería nativa de `webp-imageio` no cargó. Comprueba que el servidor sea Linux x86-64 y que `/tmp` sea escribible (el servicio usa `PrivateTmp=true`).
- **“El servidor está procesando otras fotografías”**: se alcanzó el límite de `IMAGENES_CONCURRENCIA`; reintenta o súbelo si el VPS tiene RAM suficiente.

## Temas y advertencias

- Los temas se guardan en la cookie `invenplay_tema` y los aplica un script en el `<head>` antes de pintar, para evitar el destello. Están disponibles en los tres paneles.
- Los temas **Claro**, **Grafito** y **Menta** son planos: el sidebar, los botones, el welcome y las gráficas usan un color sólido, sin degradados, y el fondo del panel es liso.
- El **stock bajo** se marca en rojo intenso fijo (`--color-danger`, `#c70039`) en **todo** lo relacionado: celda de stock de la tabla, badge **Agotado**, tarjeta e icono de *Stock bajo* (que se enciende cuando el contador es mayor a 0), datos de stock bajo por local, modal del local y mensajes de error. Ese rojo **no cambia con el tema**.

## Antes de publicar en producción

Cambios ya implementados:

- CORS configurable con `CORS_ALLOWED_ORIGINS`.
- Credenciales de base de datos por variables de entorno (`DB_*`); `DB_PASSWORD` es obligatoria y ya no está escrita en el repositorio.
- Pool de conexiones HikariCP con renovación de conexiones y cierre de la sesión JPA al terminar cada petición.
- **Sin configuración de correo/SMTP**: la atención es por WhatsApp y no se envían correos desde la aplicación.
- Frontend preparado para el mismo dominio (`PROD_URL: ''` en `Frond/js/config.js`).
- Páginas HTML dentro del jar y servidas por rutas con autorización de sesión y rol. Nginx ya no publica `.html`.
- Contraseñas con BCrypt y migración automática de las antiguas.
- **Fotografías de producto** comprimidas a WebP (máximo 800×800, calidad 0.78) antes de guardarse en el disco del VPS. En PostgreSQL solo queda la ruta relativa; la imagen se sirve por `/api/imagenes/producto/{id}` con control de sesión y de empresa.
- Archivos listos en `deploy/`: systemd, Nginx, variables de entorno, script de assets y respaldos.

Antes de abrir al público:

- Rotar la contraseña de la base de datos y revocar la contraseña de aplicación de Gmail que quedaron en el historial del repositorio.
- Crear un usuario de PostgreSQL distinto de `postgres`.
- Compilar el jar (`cd Back && .\mvnw.cmd clean package`) para que las páginas queden dentro de `BOOT-INF/classes/paginas/`.
- Aplicar `deploy/migraciones-produccion/20-imagen-producto.sql` si la base aún no tiene `inventario.imagen_ruta` (la aplicación falla al consultar productos si la columna no existe).
- Definir `IMAGENES_DIRECTORIO=/var/lib/invenplay/imagenes` y comprobar que el usuario `invenplay` puede escribir ahí (`StateDirectory=invenplay` del servicio lo crea).
- Publicar **solo los assets** con `sudo bash deploy/publicar-frontend.sh`. No copies los HTML a `/var/www`: deben quedar fuera del alcance de Nginx.
- Instalar el nuevo `deploy/nginx-invenplay.conf` y recargar Nginx.
- Configurar HTTPS, firewall y respaldos automáticos.
- Revisar los endpoints públicos: solo el login, el CSRF y las páginas públicas deben ser accesibles sin sesión.

Ejemplo de despliegue:

```bash
# 1. Compilar (incluye los HTML en el jar)
cd Back
./mvnw clean package -DskipTests
sudo cp target/demo-0.0.1-SNAPSHOT.jar /opt/invenplay/invenplay.jar

# 2. Esquema: solo si la base aún no tiene inventario.imagen_ruta
sudo -u postgres psql -d invenplay -f /opt/invenplay/deploy/migraciones-produccion/20-imagen-producto.sql

# 3. Directorio persistente de fotografías (lo crea StateDirectory al
#    arrancar; si ya existía, conserva su contenido)
sudo install -d -o invenplay -g invenplay -m 750 /var/lib/invenplay/imagenes
sudo systemctl restart invenplay

# 4. Publicar assets (sin HTML)
cd ..
sudo bash deploy/publicar-frontend.sh

# 5. Nginx (incluye client_max_body_size 16m y /api/imagenes por /api/)
sudo cp deploy/nginx-invenplay.conf /etc/nginx/sites-available/invenplay
sudo ln -sf /etc/nginx/sites-available/invenplay /etc/nginx/sites-enabled/invenplay
sudo nginx -t && sudo systemctl reload nginx
```

Comprobar después del despliegue:

```bash
# El servicio arrancó y el codificador WebP está disponible
journalctl -u invenplay -n 100 --no-pager | grep -i "Codificador WebP"
# La ruta de fotografías es la esperada
journalctl -u invenplay -n 100 --no-pager | grep -i "Directorio de fotografías"
# Nginx acepta subidas de 15 MB (debe responder 401/403 JSON, no 413 de Nginx)
curl -s -o /dev/null -w '%{http_code}\n' -X POST https://invenplay.com/api/inventario/con-imagen
```
