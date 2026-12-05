"""Servidor de desarrollo con las mismas rutas limpias de producción.

En el sitio real, /inicio, /empresa, /dashboard, /administracion, /registro,
/recuperar y las páginas legales las resuelve Spring. Un servidor estático
normal no las conoce y devuelve 404, que es lo que rompía el registro al
redirigir a /empresa.

Uso:
    python dev-server.py <carpeta-frond> [puerto]
"""

import http.server
import os
import sys

RUTAS = {
    "/": "/Index.html",
    "/inicio": "/Inicio.html",
    "/empresa": "/Dashboar-empresa.html",
    "/dashboard": "/Dashboar-inicio.html",
    "/administracion": "/Dashboard-admin.html",
    "/registro": "/Registro.html",
    "/recuperar": "/Recuperar.html",
    "/contacto": "/Contacto.html",
    "/terminos": "/Terminos.html",
    "/privacidad": "/Privacidad.html",
    "/cookies": "/Cookies.html",
}

RAIZ = sys.argv[1] if len(sys.argv) > 1 else "."
PUERTO = int(sys.argv[2]) if len(sys.argv) > 2 else 5500


class Handler(http.server.SimpleHTTPRequestHandler):

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=RAIZ, **kwargs)

    def do_GET(self):
        camino = self.path.split("?")[0]
        destino = RUTAS.get(camino)

        if destino:
            self.send_response(302)
            self.send_header("Location", destino)
            self.end_headers()
            return

        return super().do_GET()

    def log_message(self, formato, *args):
        pass


if __name__ == "__main__":
    with http.server.ThreadingHTTPServer(("127.0.0.1", PUERTO), Handler) as servidor:
        print(f"Frontend en http://127.0.0.1:{PUERTO}/")
        servidor.serve_forever()
