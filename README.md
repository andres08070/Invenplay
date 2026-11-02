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
