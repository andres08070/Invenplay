# Guía legal y de comercialización de InvenPlay

Esta guía reúne lo que se implementó en la aplicación y lo que falta por completar antes de vender InvenPlay. No constituye asesoría jurídica: el texto final debe ser revisado por un abogado colombiano.

## 1. Qué quedó implementado

### En la aplicación (`Frond`)

- `Terminos.html`: Términos y Condiciones de uso, con identificación del proveedor, alcance del servicio, uso permitido y prohibido, cuentas y roles, propiedad intelectual, disponibilidad, limitación de responsabilidad, suspensión, ley aplicable y contacto.
- `Privacidad.html`: Política de Tratamiento de Datos Personales conforme a la Ley 1581 de 2012 y el Decreto 1074 de 2015, con datos recolectados, finalidades, base legal, derechos, procedimiento de consultas y reclamos, seguridad, encargados, retención, cookies y RNBD.
- `Cookies.html`: Política de Cookies con las tecnologías usadas actualmente.
- `Registro.html`: dos casillas de aceptación separadas y obligatorias (Términos y Condiciones / Política de Tratamiento de Datos), con enlaces a los documentos.
- `Index.html`, `Restablecer.html`, `Registro.html`: enlaces legales en el pie.
- `Dashboar-inicio.html`: enlaces legales en la barra lateral y en el modal de configuración.
- `Dashboard-admin.html`: enlaces legales en la barra lateral.
- `js/legal-config.js`: archivo único para completar los datos reales del proveedor.
- `js/registro.js`: validación de las casillas y registro local de la aceptación como evidencia de demostración.

### En la documentación

- `Documentacion/Manual Técnico y Guía de Registro DNDA - Invenplay.pdf`: manual actualizado a 13 páginas, con arquitectura real, clases reales, modelo de datos, endpoints, seguridad, marco legal, protección de datos, propiedad intelectual, licencia, guía DNDA y lista de verificación.
- `DNDA/build/generar_manual_dnda.py`: generador del manual. Permite regenerarlo cuando cambie el código o la información legal.
- `Documentacion/Legal/Contrato_Licencia_Uso_InvenPlay.md`: plantilla de contrato para licenciar o vender el software a un cliente.

## 2. Datos del proveedor

Los datos ya cargados en `Frond/js/legal-config.js` son:

```js
window.INVENPLAY_LEGAL = {
    razonSocial: "Andrés Iván González Guerrero",
    nit: "C.C. 1077294332",
    direccion: "Calle 12 #43-81-1, La Primavera, Colombia",
    correo: "andresivan0807@gmail.com",
    correoSeguridad: "andresivan0807@gmail.com",
    telefono: "+57 324 310 0882"
};
```

Recomendaciones:

1. Confirmar ciudad y departamento en la dirección (hoy dice "La Primavera, Colombia").
2. Evaluar un correo profesional en el dominio de InvenPlay (hoy se usa el correo personal).
3. Confirmar si la venta será como persona natural (Andrés Iván González Guerrero) o mediante una empresa constituida. Si creas empresa, cambia la razón social y el NIT en `legal-config.js` y vuelve a generar el manual DNDA.

El proyecto se declara como obra de **Andrés Iván González Guerrero, persona natural, C.C. 1077294332**, quien es autor y titular de los derechos. Si en el futuro participan otras personas, firma cesiones de derechos patrimoniales a tu favor.


## 3. Evidencia de aceptación en el registro

La pantalla de registro ya exige aceptar los dos documentos por separado. Sin embargo, `Registro.html` es actualmente una demostración: no crea el usuario en el backend.

Para que la aceptación tenga valor probatorio, el registro real debe guardar en la base de datos, como mínimo:

- Identificación del usuario.
- Fecha y hora de aceptación.
- Versión de los Términos y Condiciones aceptada.
- Versión de la Política de Tratamiento de Datos aceptada.
- Dirección IP y canal de aceptación, si es posible.
- Texto exacto o enlace permanente a la versión aceptada.

Recomendación: crear una tabla `aceptaciones_legales` con `id_usuario`, `documento`, `version`, `fecha_aceptacion`, `ip` y `user_agent`. El backend debe registrar la aceptación dentro de la misma transacción en la que crea el usuario.

## 3.1 Base de datos y respaldos

El respaldo completo de PostgreSQL está en `Invenplay.sql` (esquema, funciones, triggers, índices y datos). Se verificó su restauración en una base temporal: crea las 10 tablas, los 2 triggers de auditoría y carga los datos sin errores.

- No publiques ni entregues este archivo: contiene datos reales y contraseñas.
- Está excluido del repositorio mediante `.gitignore`.
- Antes de una entrega o venta, genera un respaldo limpio o anonimiza los datos.
- Las contraseñas existentes se migran a BCrypt en el primer inicio de sesión correcto.

## 4. Inventario de datos y tratamiento

Antes de comercializar, documenta internamente:

| Aspecto | Qué definir |
|---|---|
| Responsable | Quién decide sobre los datos y aparece en la política. |
| Encargados | Hosting, base de datos, correo, soporte, analítica. |
| Datos | Registro, contacto, credenciales, inventario, ventas, auditoría. |
| Finalidades | Prestación del servicio, seguridad, soporte, facturación, ley. |
| Base legal | Autorización, contrato, obligación legal, interés legítimo. |
| Conservación | Cuánto tiempo se guarda cada dato y cómo se elimina. |
| Transferencias | Si hay proveedores fuera de Colombia y qué garantías existen. |
| Seguridad | Roles, cifrado, respaldos, auditoría, gestión de incidentes. |
| Derechos | Canal y procedimiento para consultas, reclamos y supresión. |

## 5. Seguridad mínima antes de publicar

- Usar HTTPS en producción y redirigir HTTP a HTTPS.
- No publicar credenciales de base de datos ni contraseñas SMTP en el repositorio.
- Cambiar la contraseña de aplicación de Gmail usada para el correo y rotarla si estuvo expuesta.
- Restringir CORS al dominio real de producción.
- Verificar autorización en cada endpoint, no solo en la interfaz.
- Guardar contraseñas con hash seguro. **Implementado:** las contraseñas nuevas usan BCrypt y las antiguas en texto plano se migran en el primer inicio de sesión correcto.
- Configurar respaldos automáticos y probar la restauración.
- Revisar permisos de la base de datos y del servidor.
- Definir un procedimiento para incidentes de seguridad.
- Revisar dependencias y actualizar vulnerabilidades.

## 6. Protección de datos

La política publicada cubre los elementos mínimos. Antes de operar con datos de terceros:

1. Verifica si debes inscribir tus bases de datos en el RNBD de la Superintendencia de Industria y Comercio.
2. Define el canal de consultas y reclamos y responde dentro de los plazos legales (15 días hábiles, prorrogables).
3. Si tratas datos por cuenta de tus clientes, firma un contrato de encargo de tratamiento.
4. No solicites datos sensibles que no sean necesarios.
5. Si usas analítica o publicidad, actualiza la Política de Cookies y habilita preferencias.
6. Si transfieres datos fuera de Colombia, documenta la base legal y las garantías.

## 7. Propiedad intelectual y DNDA

- El manual DNDA actualizado incluye la sección legal y de protección de datos.
- Antes de radicar, confirma que los datos de autor y titular sean correctos.
- Si otras personas colaboraron en el código, firma cesiones de derechos patrimoniales a tu favor.
- Conserva copia del código fuente y de la documentación de la versión registrada.
- Verifica la disponibilidad de la marca InvenPlay y evalúa su registro ante la SIC.
- Revisa las licencias de las librerías y servicios de terceros que usa el proyecto.

## 8. Venta o licencia del software

Para vender InvenPlay a un cliente, usa la plantilla `Contrato_Licencia_Uso_InvenPlay.md` y ajusta como mínimo:

- Partes y datos del cliente.
- Alcance: número de usuarios, sedes, módulos y ambiente (nube o instalado).
- Precio, forma de pago, renovación y mora.
- Entrega, instalación, capacitación y soporte.
- Actualizaciones y mantenimiento.
- Propiedad intelectual y licencia.
- Datos personales y confidencialidad.
- Garantías y limitación de responsabilidad.
- Terminación y devolución de datos.
- Ley aplicable y solución de controversias.

No vendas el código fuente ni entregues copias ilimitadas si el modelo es de suscripción. Si vendes el código, hazlo con un contrato de cesión o licencia exclusiva revisado por un abogado.

## 9. Lista de verificación antes de vender

- [x] Nombre, cédula, correo, dirección y teléfono del proveedor cargados en `Frond/js/legal-config.js`.
- [x] Autor y titular del manual DNDA actualizados a Andrés Iván González Guerrero, C.C. 1077294332, con domicilio y teléfono.
- [x] CORS configurable por variable de entorno (`CORS_ALLOWED_ORIGINS`).
- [x] Credenciales de base de datos, correo y URL del frontend parametrizadas por variables de entorno.- [ ] Términos y Condiciones revisados por un abogado.
- [ ] Política de Tratamiento de Datos revisada por un abogado.
- [ ] Política de Cookies revisada y actualizada.
- [ ] Aceptación legal registrada en el backend.
- [x] Contraseñas almacenadas con hash (BCrypt), con migración de las antiguas.
- [ ] Endpoints protegidos; hoy `SecurityConfig` los deja públicos.
- [ ] Manual DNDA actualizado y soportes archivados.
- [ ] Cesiones de derechos firmadas, si participaron otras personas.
- [ ] Marca verificada o registrada.
- [ ] Contrato de licencia listo.
- [ ] HTTPS, CORS y credenciales de producción configurados.
- [ ] Guía de despliegue aplicada: `Documentacion/Despliegue/Guia_Despliegue_Produccion.md`.
- [ ] Credenciales de correo y base de datos fuera del repositorio.
- [ ] Respaldo `Invenplay.sql` revisado, sin datos personales para entrega.
- [ ] Respaldos y plan de recuperación probados.
- [ ] Evaluación de RNBD realizada.
- [ ] Obligaciones de facturación electrónica y consumidor evaluadas.

## 10. Limitación

Este material es una base técnica y documental. No sustituye la revisión de un abogado colombiano ni la asesoría contable o tributaria. Las normas y los requisitos de la DNDA pueden cambiar; verifica siempre la información oficial vigente.
