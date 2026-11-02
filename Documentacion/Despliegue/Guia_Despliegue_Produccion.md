# Guía de despliegue en producción — InvenPlay

Esta guía explica cómo subir InvenPlay a un servidor Linux (Ubuntu 24.04 LTS) con
PostgreSQL 18, Java 25, Nginx y HTTPS. Está pensada para un servidor propio o un
VPS (DigitalOcean, Hetzner, AWS Lightsail, Hostinger, etc.).

> **Importante:** esta guía es técnica, no legal. Antes de abrir el servicio al
> público, los documentos de `Frond/Terminos.html`, `Frond/Privacidad.html` y
> `Frond/Cookies.html` deben ser revisados por un abogado colombiano.

---

## 1. Arquitectura que se va a montar

```
Internet
   │ HTTPS (443)
   ▼
Nginx ──► /var/www/invenplay      (frontend estático: HTML, CSS, JS)
   │
   └──► /api/ ──► 127.0.0.1:8080  (Spring Boot, solo escucha local)
                        │
                        ▼
                 PostgreSQL 18 (127.0.0.1:5432)
```

- Un solo dominio: `https://tudominio.com`.
- El frontend llama a `/api/...` con rutas relativas.
- El backend **no** se expone directamente a Internet: solo Nginx.
- PostgreSQL **no** se expone a Internet: solo escucha en localhost.

---

## 2. Requisitos del servidor

| Recurso | Mínimo recomendado |
|---|---|
| Sistema operativo | Ubuntu 24.04 LTS (o 22.04 LTS) |
| RAM | 2 GB (1 GB puede funcionar, pero con swap) |
| Disco | 20 GB |
| CPU | 1–2 vCPU |
| Dominio | Uno registrado, con acceso al DNS |

Registros DNS que debes crear en tu proveedor de dominio:

| Tipo | Nombre | Valor |
|---|---|---|
| A | `@` | IP pública del servidor |
| A | `www` | IP pública del servidor |

Espera a que el DNS propague antes de pedir el certificado HTTPS.

---

## 3. Cambios que ya quedaron hechos en el proyecto

Estos cambios ya están en el código y no tienes que repetirlos:

1. **CORS configurable** por variable de entorno:
   - `Back/.../config/SecurityConfig.java` ya no tiene `localhost` fijo.
   - Lee `app.cors.allowed-origins` / `CORS_ALLOWED_ORIGINS`.
2. **Credenciales configurables** en `Back/src/main/resources/application.properties`:
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
   - `MAIL_USERNAME`, `MAIL_PASSWORD`
   - `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`, `SERVER_PORT`
   - Los valores actuales son solo para desarrollo local.
3. **Frontend listo para mismo dominio**:
   - `Frond/js/config.js` tiene `PROD_URL: ''`, así que en producción usa
     rutas relativas `/api/...`.
   - Si el backend va en otro dominio, cambia `PROD_URL` por la URL completa.
4. **Soporte para Nginx**:
   - `server.forward-headers-strategy=framework` para respetar `X-Forwarded-*`.
5. **Archivos de despliegue** en `deploy/`:
   - `invenplay.service` (servicio systemd)
   - `nginx-invenplay.conf` (sitio de Nginx)
   - `invenplay.env.example` (variables de entorno)
   - `backup-invenplay.sh` (respaldo diario)
6. **Contraseñas con BCrypt** (las antiguas se migran en el primer login).

---

## 4. Lo que debes cambiar tú antes de subir

### 4.1 Dominio

Reemplaza `tudominio.com` por tu dominio real en:

- `deploy/nginx-invenplay.conf`
- `deploy/invenplay.env.example` (al crear el archivo real)
- Si usas otro dominio para la API, también en `Frond/js/config.js`.

### 4.2 Credenciales

En el servidor **no** uses las credenciales de desarrollo. Crea unas nuevas:

- Contraseña nueva para el usuario de PostgreSQL `invenplay`.
- Contraseña de aplicación **nueva** de Gmail para el correo.
- Si el repositorio es público, rota también las credenciales antiguas porque
  quedaron en el historial de Git.

### 4.3 Base de datos

`Invenplay.sql` contiene datos reales y contraseñas en texto plano:

- **No** lo pongas dentro de `/var/www/invenplay` (sería descargable por cualquiera).
- Guárdalo en `/opt/invenplay` con permisos `600`.
- Después del despliegue, cambia la contraseña de los usuarios existentes.
- Para una venta o entrega, genera un respaldo sin datos personales.

### 4.4 Pendiente técnico antes de abrir al público

`SecurityConfig` sigue dejando **públicos** todos los endpoints de la API
(`permitAll`). Cualquiera que conozca la URL puede consultar o modificar datos.
Antes de operar con clientes reales conviene implementar autenticación por token
(JWT o sesión) y ajustar el frontend. Si quieres, esto se puede hacer como
siguiente paso.

---

## 5. Preparar el servidor

Conéctate por SSH:

```bash
ssh usuario@IP_DEL_SERVIDOR
```

Actualiza el sistema:

```bash
sudo apt update && sudo apt upgrade -y
```

### 5.1 Zona horaria

```bash
sudo timedatectl set-timezone America/Bogota
```

### 5.2 Java 25 (Eclipse Temurin)

```bash
sudo apt install -y wget gpg apt-transport-https
sudo mkdir -p /etc/apt/keyrings
wget -qO- https://packages.adoptium.net/artifactory/api/gpg/key/public \
  | sudo gpg --dearmor -o /etc/apt/keyrings/adoptium.gpg

echo "deb [signed-by=/etc/apt/keyrings/adoptium.gpg] https://packages.adoptium.net/artifactory/deb $(. /etc/os-release && echo $VERSION_CODENAME) main" \
  | sudo tee /etc/apt/sources.list.d/adoptium.list

sudo apt update
sudo apt install -y temurin-25-jdk
java -version
```

Debe mostrar Java 25.

### 5.3 PostgreSQL 18

```bash
sudo apt install -y postgresql-common
sudo /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh
sudo apt install -y postgresql-18
psql --version
```

Debe mostrar `psql (PostgreSQL) 18.x`.

> El respaldo `Invenplay.sql` fue generado con PostgreSQL 18 y usa las marcas
> `\restrict` / `\unrestrict`. **Debes importarlo con `psql` 18**; con versiones
> anteriores falla.

### 5.4 Nginx

```bash
sudo apt install -y nginx
sudo systemctl enable --now nginx
```

### 5.5 Usuario del sistema para la aplicación

```bash
sudo useradd --system --home /opt/invenplay --shell /usr/sbin/nologin invenplay
sudo mkdir -p /opt/invenplay /etc/invenplay /var/www/invenplay
sudo chown -R invenplay:invenplay /opt/invenplay
```

### 5.6 Subir los archivos de despliegue

Desde tu computador (PowerShell, en la carpeta del proyecto):

```powershell
scp .\deploy\invenplay.service .\deploy\nginx-invenplay.conf .\deploy\invenplay.env.example .\deploy\backup-invenplay.sh usuario@IP_DEL_SERVIDOR:/tmp/
```

---

## 6. Crear la base de datos y restaurar el respaldo

### 6.1 Crear usuario y base

```bash
sudo -u postgres psql
```

Dentro de `psql` (cambia `CONTRASENA_FUERTE`):

```sql
CREATE ROLE invenplay LOGIN PASSWORD 'CONTRASENA_FUERTE';
CREATE DATABASE invenplay OWNER invenplay;
\q
```

### 6.2 Subir el respaldo

Desde tu computador (PowerShell, en la carpeta del proyecto):

```powershell
scp .\Invenplay.sql usuario@IP_DEL_SERVIDOR:/tmp/Invenplay.sql
```

En el servidor:

```bash
sudo mv /tmp/Invenplay.sql /opt/invenplay/Invenplay.sql
sudo chown invenplay:invenplay /opt/invenplay/Invenplay.sql
sudo chmod 600 /opt/invenplay/Invenplay.sql
```

### 6.3 Restaurar

```bash
sudo -u postgres psql -d invenplay -v ON_ERROR_STOP=1 -f /opt/invenplay/Invenplay.sql
```

Verifica que cargó:

```bash
sudo -u postgres psql -d invenplay -c "\dt"
sudo -u postgres psql -d invenplay -c "SELECT count(*) FROM usuarios;"
```

### 6.4 Dar permisos al usuario de la aplicación

El respaldo crea las tablas como `postgres`. El usuario `invenplay` necesita
permisos para leer y escribir:

```bash
sudo -u postgres psql -d invenplay
```

```sql
GRANT CONNECT ON DATABASE invenplay TO invenplay;
GRANT USAGE ON SCHEMA public TO invenplay;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO invenplay;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO invenplay;
GRANT EXECUTE ON FUNCTION public.fn_auditoria() TO invenplay;
\q
```

Prueba la conexión:

```bash
PGPASSWORD='CONTRASENA_FUERTE' psql -h 127.0.0.1 -U invenplay -d invenplay -c "SELECT 1;"
```

---

## 7. Compilar y subir el backend

### 7.1 Compilar en tu computador

En Windows, desde la carpeta `Back`:

```powershell
cd .\Back
.\mvnw.cmd clean package -DskipTests
```

El archivo queda en:

```
Back\target\demo-0.0.1-SNAPSHOT.jar
```

### 7.2 Subirlo al servidor

```powershell
scp .\Back\target\demo-0.0.1-SNAPSHOT.jar usuario@IP_DEL_SERVIDOR:/tmp/invenplay.jar
```

En el servidor:

```bash
sudo mv /tmp/invenplay.jar /opt/invenplay/invenplay.jar
sudo chown invenplay:invenplay /opt/invenplay/invenplay.jar
sudo chmod 640 /opt/invenplay/invenplay.jar
```

---

## 8. Configurar las variables de entorno

Crea el archivo real a partir del ejemplo:

```bash
sudo cp /tmp/invenplay.env.example /etc/invenplay/invenplay.env
sudo nano /etc/invenplay/invenplay.env
```

Contenido de ejemplo (cambia todos los valores):

```env
SERVER_PORT=8080

DB_URL=jdbc:postgresql://localhost:5432/invenplay
DB_USERNAME=invenplay
DB_PASSWORD=CONTRASENA_FUERTE

CORS_ALLOWED_ORIGINS=https://tudominio.com,https://www.tudominio.com
FRONTEND_URL=https://tudominio.com

MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=andresivan0807@gmail.com
MAIL_PASSWORD=CONTRASENA_DE_APLICACION_NUEVA
```

Permisos:

```bash
sudo chown root:invenplay /etc/invenplay/invenplay.env
sudo chmod 640 /etc/invenplay/invenplay.env
```

> `FRONTEND_URL` se usa en el enlace del correo de recuperación de contraseña.
> Si queda mal, el enlace llevará a `localhost`.

---

## 9. Crear el servicio systemd

El archivo ya está en `/tmp`; instálalo y activa el servicio:

```bash
sudo cp /tmp/invenplay.service /etc/systemd/system/invenplay.service
sudo systemctl daemon-reload
sudo systemctl enable --now invenplay
sudo systemctl status invenplay
```

Ver logs en vivo:

```bash
sudo journalctl -u invenplay -f
```

Probar el backend localmente en el servidor:

```bash
curl -i http://127.0.0.1:8080/api/categorias
```

Si responde (aunque sea un error controlado), el backend está arriba.

---

## 10. Publicar el frontend

Desde tu computador:

```powershell
scp -r .\Frond\* usuario@IP_DEL_SERVIDOR:/tmp/frond/
```

En el servidor:

```bash
sudo rm -rf /var/www/invenplay/*
sudo mv /tmp/frond/* /var/www/invenplay/
sudo chown -R www-data:www-data /var/www/invenplay
sudo chmod -R 755 /var/www/invenplay
```

Verifica que existan:

```bash
ls /var/www/invenplay/Index.html
ls /var/www/invenplay/js/config.js
ls /var/www/invenplay/Terminos.html
ls /var/www/invenplay/Privacidad.html
ls /var/www/invenplay/Cookies.html
```

> **No** subas `Invenplay.sql`, `Back/`, `Documentacion/` ni la carpeta `DNDA/`
> a `/var/www/invenplay`. Solo va el contenido de `Frond/`.

---

## 11. Configurar Nginx

```bash
sudo cp /tmp/nginx-invenplay.conf /etc/nginx/sites-available/invenplay
sudo ln -sf /etc/nginx/sites-available/invenplay /etc/nginx/sites-enabled/invenplay
sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t
sudo systemctl reload nginx
```

Abre `http://tudominio.com`. Debe cargar el login de InvenPlay y la API debe
funcionar (prueba iniciar sesión).

---

## 12. Activar HTTPS (gratis con Let's Encrypt)

```bash
sudo apt install -y certbot python3-certbot-nginx
sudo certbot --nginx -d tudominio.com -d www.tudominio.com
```

Certbot modifica Nginx para redirigir HTTP a HTTPS y renueva el certificado
automáticamente.

Comprueba la renovación:

```bash
sudo certbot renew --dry-run
```

---

## 13. Firewall

```bash
sudo ufw allow OpenSSH
sudo ufw allow 'Nginx Full'
sudo ufw enable
sudo ufw status
```

No abras los puertos `8080` (backend) ni `5432` (PostgreSQL).

---

## 14. Respaldos automáticos

Copia el script:

```bash
sudo cp /tmp/backup-invenplay.sh /usr/local/bin/backup-invenplay.sh
sudo chmod 750 /usr/local/bin/backup-invenplay.sh
```

Pruébalo:

```bash
sudo /usr/local/bin/backup-invenplay.sh
ls -lh /var/backups/invenplay/
```

Prográmalo todos los días a las 3:00 a. m.:

```bash
sudo crontab -e
```

Añade:

```cron
0 3 * * * /usr/local/bin/backup-invenplay.sh >> /var/log/invenplay-backup.log 2>&1
```

Restaurar un respaldo:

```bash
sudo systemctl stop invenplay
sudo -u postgres pg_restore -d invenplay --clean --if-exists /var/backups/invenplay/invenplay-AAAAMMDD-HHMMSS.dump
sudo systemctl start invenplay
```

> Prueba la restauración al menos una vez. Un respaldo que nunca se restauró no
> es un respaldo confiable.

---

## 15. Actualizar la aplicación

1. Compila el nuevo JAR en tu computador.
2. Súbelo a `/tmp/invenplay.jar`.
3. En el servidor:

```bash
sudo systemctl stop invenplay
sudo mv /tmp/invenplay.jar /opt/invenplay/invenplay.jar
sudo chown invenplay:invenplay /opt/invenplay/invenplay.jar
sudo systemctl start invenplay
sudo systemctl status invenplay
```

Si cambió el frontend, vuelve a subir `Frond/`.

---

## 16. Problemas frecuentes

| Síntoma | Causa probable | Solución |
|---|---|---|
| Nginx muestra 502 | El backend no está corriendo | `sudo systemctl status invenplay` y `journalctl -u invenplay -n 100` |
| Error de CORS | Dominio no autorizado | Revisa `CORS_ALLOWED_ORIGINS` y reinicia el servicio |
| El correo de recuperación lleva a `localhost` | `FRONTEND_URL` incorrecta | Corrige la variable y reinicia |
| Error al importar el SQL | `psql` es anterior a 18 | Instala `postgresql-18` y usa su `psql` |
| La API responde 401/403 inesperado | Spring Security | Revisa `SecurityConfig` y los logs |
| No se ven los documentos legales | Faltan archivos | Verifica `Terminos.html`, `Privacidad.html`, `Cookies.html`, `css/legal.css`, `js/legal-config.js` |
| El favicon no cambia | Caché de Chrome | Ya se usa `?v=2`; fuerza recarga o sube la versión |

---

## 17. Lista de verificación final

- [ ] Dominio apunta al servidor (registros A).
- [ ] Java 25 instalado (`java -version`).
- [ ] PostgreSQL 18 instalado y respaldo importado.
- [ ] Usuario `invenplay` con permisos, no `postgres`.
- [ ] Contraseñas nuevas y fuera del repositorio (`/etc/invenplay/invenplay.env`).
- [ ] Contraseña de aplicación de Gmail rotada.
- [ ] JAR compilado y servicio `invenplay` activo.
- [ ] Frontend publicado en `/var/www/invenplay`.
- [ ] `PROD_URL: ''` en `Frond/js/config.js` (mismo dominio).
- [ ] Nginx con `/api/` hacia `127.0.0.1:8080`.
- [ ] HTTPS activo y renovación automática probada.
- [ ] Firewall activo; puertos 8080 y 5432 cerrados.
- [ ] Login, inventario, ventas y recuperación de contraseña probados en producción.
- [ ] Respaldos automáticos funcionando y restauración probada.
- [ ] Documentos legales revisados por un abogado.
- [ ] `Invenplay.sql` fuera de la carpeta pública y con permisos `600`.
- [ ] Contraseñas de los usuarios existentes cambiadas.
- [ ] Autenticación real de la API implementada (pendiente recomendado).

---

## 18. Notas sobre la versión de Spring Boot

El proyecto usa Spring Boot `4.2.0-M2` (versión milestone). Funciona, pero para
producción se recomienda una versión estable. Si decides actualizar, hazlo en
una rama aparte, compila y prueba todo antes de subir. No es obligatorio para el
primer despliegue.
