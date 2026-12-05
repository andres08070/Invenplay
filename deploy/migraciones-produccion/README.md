# Migraciones de producción - InvenPlay (inventario por local)

Estos scripts alinean la base de datos de producción con el código actual, en el
que **cada producto del inventario pertenece a un local** (una cuenta con rol
`Empleado`) de una empresa.

No borran tablas, no borran columnas y no borran registros. Todos son
idempotentes: se pueden volver a ejecutar sin efecto.

## Modelo real (no hay tabla de locales)

| Concepto | Dónde vive |
|---|---|
| Empresa | fila de `usuarios` con rol `Empresa` |
| Local | fila de `usuarios` con rol `Empleado` y `id_empresa` apuntando a la empresa |
| Vendedor | fila de `usuarios` con rol `Vendedor`, `id_empresa` = empresa e `id_empleado` = empleado del que depende |
| Producto | fila de `inventario` con `id_usuario` = empresa y `id_empleado` = local |
| Venta | fila de `ventas` con `id_usuario` = empresa dueña, `id_empleado` = local e `id_vendedor` = cuenta que vendió |

- Un empleado **es** un local: no existe una tabla `locales` separada.
- Un vendedor **no** es un local con inventario: depende de un empleado y vende el inventario de ese empleado. Varios vendedores pueden depender del mismo empleado, pero un vendedor solo de uno.
- `inventario.id_empleado` puede ser `NULL`. Ese es el estado de los productos
  creados antes del cambio; el código actual **no los muestra en ningún panel**
  hasta que se les asigne un local.
- `ventas.id_usuario` es la empresa dueña del historial. El local dentro del
  cual cuenta la venta está en `ventas.id_empleado` y la cuenta que la registró
  (empleado o vendedor) en `ventas.id_vendedor`. En las ventas históricas
  `id_empleado`/`id_vendedor` pueden quedar `NULL` y el código sigue leyendo al
  vendedor desde `id_usuario`.

## Orden de ejecución

Respaldo obligatorio antes de empezar:

```bash
pg_dump -Fc invenplay > invenplay-antes-locales.dump
```

```bash
psql -U invenplay -d invenplay -f 00-diagnostico.sql

psql -U invenplay -d invenplay -f 01-usuarios-empresa.sql
#   -> si quedan locales sin empresa, asociarlos desde el panel de administración

psql -U invenplay -d invenplay -f 02-inventario-local-estructura.sql

psql -U invenplay -d invenplay -f 03-inventario-local-asignar-un-local.sql
#   -> revisar el informe final: empresas con varios locales o sin locales
#   -> si se acepta la regla "todo al local más antiguo":
# psql -U invenplay -d invenplay -f 03b-inventario-local-asignar-todos.sql

psql -U invenplay -d invenplay -f 04-movimientos-inventario.sql

psql -U invenplay -d invenplay -f 05-verificacion.sql

# Opcional, al final: deja el esquema igual al de desarrollo.
psql -U invenplay -d invenplay -f 06-alinear-esquema-local.sql

# Rol Vendedor (ventas y reportes, sin gestion de inventario).
psql -U invenplay -d invenplay -f 07-rol-vendedor.sql

# Jerarquia Empresa -> Empleado -> Vendedor (vendedor ligado a un empleado).
psql -U invenplay -d invenplay -f 08-jerarquia-vendedor.sql

# Caja fisica/digital por local y fiados.
psql -U invenplay -d invenplay -f 09-caja-fiados.sql

# Abonos parciales de fiados.
psql -U invenplay -d invenplay -f 10-fiados-abonos.sql

# Cierre de caja por sesiones.
psql -U invenplay -d invenplay -f 11-cierre-caja.sql

# Devoluciones totales de ventas (stock, caja y motivo).
psql -U invenplay -d invenplay -f 12-devoluciones.sql

# Planes de suscripción y pagos con Wompi.
psql -U invenplay -d invenplay -f 13-pagos-wompi.sql

# Configuración de pagos (llaves de Wompi desde el panel).
psql -U invenplay -d invenplay -f 14-configuracion-pagos.sql

# Locales adicionales de pago.
psql -U invenplay -d invenplay -f 15-locales-planes.sql

# Locales por membresía mensual (licencias con vencimiento).
psql -U invenplay -d invenplay -f 16-locales-mensuales.sql

# Reactivación de locales al recomprar licencias.
psql -U invenplay -d invenplay -f 17-locales-reactivacion.sql

# Recuperación de contraseña por código de correo.
psql -U invenplay -d invenplay -f 18-recuperacion-contrasena.sql

# Marca de promoción en los planes de suscripción.
psql -U invenplay -d invenplay -f 19-planes-promocion.sql

# Fotografía optimizada del producto (columna inventario.imagen_ruta).
psql -U invenplay -d invenplay -f 20-imagen-producto.sql
```

## Qué hace cada archivo

| Archivo | Cambios en la base |
|---|---|
| `00-diagnostico.sql` | Solo lectura. Informa qué falta y cuántos productos quedarían invisibles. |
| `01-usuarios-empresa.sql` | `usuarios.id_empresa`, NIT opcional, FK, CHECK de no ser su propia empresa, índice. |
| `02-inventario-local-estructura.sql` | `inventario.id_empleado`, retiro de la unicidad por empresa (por columnas, no por nombre), unicidad nueva por local, FK e índice. |
| `03-...asignar-un-local.sql` | Asigna los productos sin local solo cuando la empresa tiene un único local. Guarda respaldo. |
| `03b-...asignar-todos.sql` | Opcional. Asigna también los de empresas con varios locales al local más antiguo. Guarda respaldo. |
| `04-movimientos-inventario.sql` | Crea/ completa `movimientos_inventario` (motivo de restar/eliminar). |
| `05-verificacion.sql` | Solo lectura. Lista OK/FALTA y el inventario visible/invisible por empresa. |
| `06-alinear-esquema-local.sql` | Deja el esquema igual al de desarrollo: crea `movimientos_inventario` y `aceptaciones_legales`, cambia las FK a `ON DELETE CASCADE`, unifica la unicidad del inventario y **agrega `ventas.id_empleado`** (el local que vendió, nullable para conservar las ventas históricas). No borra registros. |
| `07-rol-vendedor.sql` | Agrega el rol `Vendedor` al catálogo `roles`. El vendedor se asocia a una empresa igual que un empleado, pero solo registra ventas y consulta reportes: no crea, repone, resta ni elimina productos. No modifica usuarios existentes. |
| `08-jerarquia-vendedor.sql` | Agrega `usuarios.id_empleado` (el vendedor depende de un empleado) y `ventas.id_vendedor` (la cuenta que registró la venta). Asigna un empleado a los vendedores existentes y reubica sus ventas dentro de ese local. Índices, FK y CHECK de no depender de sí mismo. No borra registros. |
| `09-caja-fiados.sql` | Agrega `ventas.metodo_pago`/`estado_pago`, la tabla `caja_movimientos` (caja física/digital del local) y la tabla `fiados` (ventas a crédito con datos del deudor). Índices, CHECK y FK. No borra registros. |
| `10-fiados-abonos.sql` | Agrega `fiados.monto_pagado` para registrar abonos parciales; los fiados ya pagados se completan con su monto. CHECK de saldo y backfill. Es idempotente. |
| `11-cierre-caja.sql` | Crea `caja_sesiones` y agrega `caja_movimientos.id_sesion`. Asocia los movimientos existentes a una sesión abierta, agrega FK, índice único de caja abierta por local e índices de consulta. Es idempotente. |
| `12-devoluciones.sql` | Agrega `ventas.devuelta`, crea `devoluciones` y permite el tipo `DEVOLUCION` en caja y el estado `DEVUELTO` en fiados. No borra información. |
| `13-pagos-wompi.sql` | Crea `planes_suscripcion` (días + precio, editable desde el panel admin) y `pagos_suscripcion` (orden, referencia única, estado, transacción de Wompi e idempotencia). Carga los cuatro paquetes de arranque. No toca usuarios ni suscripciones existentes. |
| `14-configuracion-pagos.sql` | Crea `configuracion_pagos` (una fila): ambiente, llaves de Wompi cifradas, URL de retorno y vigencia del checkout. Si la tabla está vacía, la aplicación usa las variables de entorno. No guarda ningún secreto en claro. |
| `15-locales-planes.sql` | Agrega `usuarios.locales_extra` (cupos de locales) y las columnas `tipo`, `locales` e `id_plan_local` en `pagos_suscripcion`; crea `planes_local` con los paquetes de arranque. No toca suscripciones ni pagos existentes. |
| `16-locales-mensuales.sql` | Agrega `planes_local.dias`, crea `licencias_local` (una fila por compra, con `fecha_fin`) y convierte los cupos permanentes existentes en una licencia de 30 días. Ajusta los precios de arranque (1 local = 10.000). |
| `17-locales-reactivacion.sql` | Agrega `usuarios.bloqueado_por_licencia` para distinguir los locales inactivados por vencimiento (que se reactivan al recomprar) de los desactivados a mano por el administrador. |
| `18-recuperacion-contrasena.sql` | Crea `recuperacion_contrasena`: códigos de 6 dígitos con hash, vencimiento, intentos y límites por IP. |
| `19-planes-promocion.sql` | Agrega `planes_suscripcion.promocion` (booleano, por defecto `false`). Los planes marcados se resaltan con borde especial y el distintivo "En promoción" en la portada, el panel de empresa y la administración. Es idempotente. |
| `20-imagen-producto.sql` | Agrega `inventario.imagen_ruta` (`varchar(255)`, nullable): la ruta relativa del WebP optimizado dentro del directorio de fotografías. No guarda imágenes ni Base64 en la base y no toca los productos existentes (quedan sin fotografía). Es idempotente. |
| `99-revertir-asignacion.sql` | Deshace la asignación de 03/03b usando la tabla de respaldo. |

## Detalles importantes

- **La unicidad antigua se busca por columnas, no por nombre.** En producción la
  restricción puede llamarse `uq_codigo_empresa`, `inventario_id_usuario_codigo_key`
  o como la haya creado la herramienta con la que se armó la base. El script 02
  detecta cualquier índice único sobre `(id_usuario, codigo)` o
  `(id_usuario, codigo_barras)` y lo retira. Si no se retira, no se pueden tener
  dos locales con el mismo código de producto.
- **`uq_codigo_local` no protege las filas con `id_empleado` NULL.** En PostgreSQL
  dos NULL no chocan entre sí. Mientras existan productos sin local, esa unicidad
  no aplica para ellos; se vuelve efectiva cuando se asignan.
- **Borrar un local no borra sus productos**, pero los deja sin local
  (`ON DELETE SET NULL`) y por lo tanto invisibles. Antes de eliminar un local hay
  que mover o eliminar su inventario.
- **Borrar un local no borra sus ventas**: `ventas.id_empleado` queda `NULL`
  (`ON DELETE SET NULL`) y la venta sigue en el historial de la empresa. Borrar la
  **empresa** sí borra sus ventas (`ventas.id_usuario` tiene `ON DELETE CASCADE`).
- La tabla `inventario_asignacion_respaldo` es auxiliar, no la usa la aplicación.
  Se puede eliminar cuando la asignación esté validada:
  `DROP TABLE public.inventario_asignacion_respaldo;`
- El script viejo `deploy/migracion-inventario-locales.sql` queda reemplazado por
  `02` + `03`: aquel borraba restricciones por nombre y no contempla nombres
  alternativos.
