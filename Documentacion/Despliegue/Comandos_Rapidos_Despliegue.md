# Comandos rápidos para subir InvenPlay

Copia y pega esto, cambiando `usuario` y `IP_DEL_SERVIDOR` y `tudominio.com`.

## En tu PC (compilar + subir)

```powershell
# 1) Compilar backend
cd "C:\Users\andre\OneDrive\Documentos\Proyectos github\Invenplay\Back"
.\mvnw.cmd clean package -DskipTests

# 2) Subir JAR
scp .\target\demo-0.0.1-SNAPSHOT.jar usuario@IP_DEL_SERVIDOR:/tmp/invenplay.jar

# 3) Subir frontend
cd "..\Frond"
scp -r .\* usuario@IP_DEL_SERVIDOR:/tmp/frond/

# 4) Subir archivos de despliegue
cd ".."
scp deploy\invenplay.service deploy\nginx-invenplay.conf deploy\invenplay.env.example deploy\backup-invenplay.sh usuario@IP_DEL_SERVIDOR:/tmp/
```

## En el servidor

```bash
# 1) Instalar JAR
sudo mv /tmp/invenplay.jar /opt/invenplay/invenplay.jar
sudo chown invenplay:invenplay /opt/invenplay/invenplay.jar
sudo chmod 640 /opt/invenplay/invenplay.jar

# 2) Instalar frontend
sudo rm -rf /var/www/invenplay/*
sudo mv /tmp/frond/* /var/www/invenplay/
sudo chown -R www-data:www-data /var/www/invenplay
sudo chmod -R 755 /var/www/invenplay

# 3) Crear env (primera vez)
sudo cp /tmp/invenplay.env.example /etc/invenplay/invenplay.env
sudo chown root:invenplay /etc/invenplay/invenplay.env
sudo chmod 640 /etc/invenplay/invenplay.env
sudo nano /etc/invenplay/invenplay.env  # corregir valores

# 4) Servicio systemd
sudo cp /tmp/invenplay.service /etc/systemd/system/invenplay.service
sudo systemctl daemon-reload
sudo systemctl enable --now invenplay

# 5) Nginx
sudo cp /tmp/nginx-invenplay.conf /etc/nginx/sites-available/invenplay
sudo ln -sf /etc/nginx/sites-available/invenplay /etc/nginx/sites-enabled/invenplay
sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t
sudo systemctl reload nginx

# 6) HTTPS
sudo apt install -y certbot python3-certbot-nginx
sudo certbot --nginx -d tudominio.com -d www.tudominio.com

# 7) Respaldos
sudo cp /tmp/backup-invenplay.sh /usr/local/bin/backup-invenplay.sh
sudo chmod 750 /usr/local/bin/backup-invenplay.sh
sudo crontab -e
```

## Restaurar la base (con Invenplay.sql)

En tu PC:

```powershell
# Subir el SQL a /tmp, nunca a /var/www
scp .\Invenplay.sql usuario@IP_DEL_SERVIDOR:/tmp/Invenplay.sql
```

En el servidor:

```bash
# Moverlo fuera de la carpeta pública y protegerlo
sudo mv /tmp/Invenplay.sql /opt/invenplay/Invenplay.sql
sudo chown invenplay:invenplay /opt/invenplay/Invenplay.sql
sudo chmod 600 /opt/invenplay/Invenplay.sql

# Crear BD y restaurar
sudo -u postgres psql -c "CREATE ROLE invenplay LOGIN PASSWORD 'CONTRASENA_FUERTE';"
sudo -u postgres psql -c "CREATE DATABASE invenplay OWNER invenplay;"
sudo -u postgres psql -d invenplay -v ON_ERROR_STOP=1 -f /opt/invenplay/Invenplay.sql

# Permisos para el usuario de la aplicación
sudo -u postgres psql -d invenplay -c "GRANT CONNECT ON DATABASE invenplay TO invenplay;"
sudo -u postgres psql -d invenplay -c "GRANT USAGE ON SCHEMA public TO invenplay;"
sudo -u postgres psql -d invenplay -c "GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO invenplay;"
sudo -u postgres psql -d invenplay -c "GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO invenplay;"
```
