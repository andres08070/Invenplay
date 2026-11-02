# -*- coding: utf-8 -*-
"""
Genera el Manual Técnico y Guía de Registro DNDA de InvenPlay,
incluyendo la sección legal y de protección de datos.

Uso:
    python DNDA/build/generar_manual_dnda.py
"""

from pathlib import Path

from reportlab.platypus import PageBreak

import dnda_lib as d

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / 'Documentacion' / 'Manual Técnico y Guía de Registro DNDA - Invenplay.pdf'

CONTENT_W = d.CONTENT_W


def h1(text):
    return d.h1(text)


def h2(text):
    return d.h2(text)


def p(text, style='body'):
    return d.P(text, style)


def story_build():
    meta = d.meta_base(
        kind='Manual técnico, guía de registro y anexo legal',
        title='Manual Técnico y Guía de Registro DNDA',
        short='Manual técnico, guía DNDA y anexo legal',
        label='Documento técnico, legal y de protección de datos',
        description=(
            'Especificación técnica de la obra InvenPlay, estructura real del código, '
            'seguridad, marco legal colombiano, política de tratamiento de datos, '
            'términos y condiciones y guía de depósito ante la Dirección Nacional de '
            'Derecho de Autor.'
        ),
        pdf_title='InvenPlay - Manual Técnico y Guía de Registro DNDA',
    )

    s = []
    s.append(p(
        'Este documento reúne la información técnica y legal de la obra <b>InvenPlay</b>. '
        'Se preparó para el depósito y registro de derecho de autor ante la Dirección '
        'Nacional de Derecho de Autor (DNDA) y para servir como soporte de la '
        'comercialización del software en Colombia. Incluye la descripción de la '
        'arquitectura, la estructura real del código fuente, el modelo de datos, los '
        'servicios, los endpoints, las medidas de seguridad y el marco legal aplicable.',
        'lead'))
    s.append(d.callout(
        'Antes de radicar el registro, verifique que los datos de autor, titular, '
        'documento de identidad y fecha de creación coincidan exactamente con los '
        'soportes que va a presentar. Este documento no sustituye la asesoría de un '
        'abogado ni la revisión oficial de la DNDA.',
        'Aviso importante'))
    s.append(PageBreak())

    s.append(h2('Contenido'))
    s.append(d.toc())
    s.append(PageBreak())

    # ------------------------------------------------------------------
    s += h1('1. Datos de la obra')
    s.append(d.table([
        ['Campo', 'Información'],
        ['Nombre de la obra', 'InvenPlay'],
        ['Tipo de obra', 'Programa de computador (soporte lógico) y documentación técnica'],
        ['Género', 'Obra literaria expresada en lenguaje de programación y documentación'],
        ['Versión', '1.0'],
        ['Año de creación', '2026'],
        ['Autor', 'Andrés Iván González Guerrero (persona natural)'],
        ['Documento de identidad', 'C.C. 1077294332'],
        ['Titular de derechos', 'Andrés Iván González Guerrero (persona natural)'],
        ['Contacto', 'andresivan0807@gmail.com'],
        ['Domicilio', 'Calle 12 #43-81-1, La Primavera, Colombia'],
        ['Teléfono', '+57 324 310 0882'],
        ['Lenguaje principal', 'Java 25 con Spring Boot 4.2 y PostgreSQL'],
        ['Interfaz', 'HTML5, CSS3 y JavaScript'],
        ['País', 'Colombia'],
    ], [130, CONTENT_W - 130], first_col_bold=True))
    s.append(d.spacer(8))
    s.append(p(
        'La obra comprende el código fuente del backend, la interfaz web, la base de '
        'datos, los scripts de migración, la documentación técnica y los documentos '
        'legales publicados en la plataforma. El registro puede hacerse sobre el '
        'conjunto de la obra o sobre los componentes que el titular decida depositar, '
        'conforme a las instrucciones de la DNDA.'))

    s += h1('2. Descripción general del sistema')
    s.append(p(
        'InvenPlay es una aplicación web para la gestión de inventario y ventas de '
        'tiendas y negocios minoristas. Permite administrar productos, categorías, '
        'unidades de medida, existencias, entradas, ventas, reportes y usuarios, con '
        'autenticación y autorización basada en roles. El sistema está diseñado para '
        'operar como software de gestión interno (SaaS) y no como plataforma de '
        'comercio electrónico B2C ni como sistema de facturación electrónica ante la '
        'DIAN en su versión actual.'))
    s += d.bullets([
        'Gestión de inventario por empresa o usuario.',
        'Registro de productos, categorías, unidades y códigos de barras.',
        'Control de entradas y salidas de existencias.',
        'Registro de ventas con detalle de productos y cálculo de totales.',
        'Reportes de ventas, productos vendidos y ganancias.',
        'Administración de usuarios, roles, estados y suscripciones.',
        'Auditoría de operaciones críticas.',
        'Recuperación de contraseña mediante enlace de un solo uso.',
    ])

    s += h1('3. Arquitectura tecnológica')
    s.append(p(
        'La aplicación sigue una arquitectura por capas desacopladas. El backend expone '
        'una API REST y el frontend consume los servicios mediante JavaScript. La '
        'persistencia se apoya en PostgreSQL y en el mapeo objeto-relacional de Spring '
        'Data JPA.'))
    s.append(d.table([
        ['Capa', 'Tecnología', 'Responsabilidad'],
        ['Presentación', 'HTML5, CSS3, JavaScript', 'Interfaz de usuario, validaciones de formulario y consumo de la API.'],
        ['API REST', 'Spring Boot, Spring Web', 'Exposición de endpoints, validación de solicitudes y respuestas JSON.'],
        ['Lógica de negocio', 'Servicios Java', 'Reglas de inventario, ventas, usuarios, reportes y recuperación de contraseña.'],
        ['Persistencia', 'Spring Data JPA, Hibernate', 'Mapeo objeto-relacional y acceso a datos.'],
        ['Base de datos', 'PostgreSQL', 'Almacenamiento transaccional, integridad y auditoría.'],
        ['Seguridad', 'Spring Security, CORS, roles', 'Control de acceso, autorización y protección de endpoints.'],
        ['Correo', 'JavaMail / SMTP', 'Envío de enlaces de recuperación de contraseña.'],
        ['Reportes', 'ReportLab / generación PDF', 'Exportación de reportes de ventas.'],
    ], [82, 135, CONTENT_W - 217], first_col_bold=True))

    s += h1('4. Estructura real del código fuente')
    s.append(p(
        'La siguiente tabla reemplaza la estructura genérica de versiones anteriores y '
        'enumera los paquetes y clases que existen realmente en el repositorio. Esta '
        'correspondencia es importante para que el depósito refleje la obra efectivamente '
        'desarrollada.'))
    s.append(d.table([
        ['Paquete', 'Clases principales', 'Descripción'],
        ['com.invenplay.demo', 'DemoApplication', 'Punto de entrada y arranque del contexto Spring Boot.'],
        ['BD', 'Usuario, Rol, Estado, Categoria, UnidadMedida, Inventario, Venta, VentaDetalle, Auditoria', 'Entidades JPA y DTO de transferencia de datos.'],
        ['Repositorio', 'RepositorioUsuario, RepositorioInventario, RepositorioVenta, RepositorioCategoria, RepositorioUnidadMedida, RepositorioRol, RepositorioEstado, RepositorioAuditoria', 'Interfaces de acceso a datos y consultas personalizadas.'],
        ['Servicio', 'InventarioServicio, VentaServicio, AdminServicio, PerfilServicio, RecuperacionServicio, ReporteServicio, ReportePdfServicio, BarcodeServicio, EmpresaUtil', 'Lógica de negocio, validaciones, seguridad y generación de reportes.'],
        ['Controlador_principal', 'Controlador_Principal, Controlador_Inventario, Controlador_Ventas, Controlador_Productos, Controlador_Categorias, Controlador_Unidades, Controlador_Reportes, Controlador_Admin', 'Endpoints REST y manejo de solicitudes.'],
        ['config', 'SecurityConfig', 'Configuración de CORS, CSRF y reglas de autorización.'],
    ], [92, 205, CONTENT_W - 297], first_col_bold=True, font='cell_small'))

    s += h1('5. Modelo de datos')
    s.append(p(
        'El modelo relacional se compone de las siguientes tablas principales. Los '
        'nombres corresponden a las anotaciones JPA del código fuente.'))
    s.append(d.table([
        ['Entidad', 'Tabla', 'Contenido'],
        ['Usuario', 'usuarios', 'Empresa, NIT, correo, contraseña, teléfono, dirección, rol, estado y fechas de suscripción.'],
        ['Rol', 'roles', 'Perfiles de acceso (por ejemplo, Administrador y Usuario).'],
        ['Estado', 'estados', 'Estado de la cuenta (activo, inactivo, suspendido).'],
        ['Categoria', 'categorias', 'Clasificación de productos.'],
        ['UnidadMedida', 'unidades_medida', 'Unidades de venta y presentación.'],
        ['Inventario', 'inventario', 'Productos, existencias, precios, código de barras y relación con el usuario.'],
        ['Venta', 'ventas', 'Cabecera de la venta, fecha, total y usuario responsable.'],
        ['VentaDetalle', 'venta_detalle', 'Productos, cantidades y valores de cada venta.'],
        ['Auditoria', 'auditoria', 'Registro de operaciones críticas y trazabilidad.'],
        ['ProductoBarcodeCache', 'productos_barcode_cache', 'Caché de consultas de códigos de barras.'],
    ], [110, 120, CONTENT_W - 230], first_col_bold=True, font='cell_small'))
    s.append(p(
        'La integridad referencial se apoya en claves foráneas y en restricciones de la '
        'base de datos. Las operaciones críticas de inventario y ventas actualizan el '
        'stock y dejan trazabilidad en la tabla de auditoría.'))

    s += h1('6. Servicios y lógica de negocio')
    s.append(d.table([
        ['Servicio', 'Función principal'],
        ['InventarioServicio', 'Consulta, creación y actualización de productos, existencias y códigos de barras.'],
        ['VentaServicio', 'Registro de ventas, validación de stock, cálculo de totales y actualización de inventario.'],
        ['AdminServicio', 'Creación, actualización, eliminación y cambio de rol, estado y suscripción de usuarios.'],
        ['PerfilServicio', 'Actualización de datos de la empresa, correo y contraseña del usuario autenticado.'],
        ['RecuperacionServicio', 'Generación de tokens de un solo uso, envío de correo y restablecimiento de contraseña.'],
        ['ReporteServicio', 'Consultas agregadas de ventas, productos vendidos y ganancias.'],
        ['ReportePdfServicio', 'Generación de reportes en formato PDF.'],
        ['BarcodeServicio', 'Consulta de códigos de barras y catálogos externos.'],
        ['EmpresaUtil', 'Utilidades de identificación y prefijos de empresa.'],
    ], [145, CONTENT_W - 145], first_col_bold=True))

    s += h1('7. API REST')
    s.append(p(
        'La API se organiza por módulos. Todas las rutas se exponen bajo el prefijo '
        '<b>/api</b> y responden en formato JSON, salvo la exportación de reportes PDF.'))
    s.append(d.table([
        ['Método', 'Ruta', 'Descripción'],
        ['POST', '/api/auth/login', 'Autenticación del usuario y entrega de datos de sesión.'],
        ['GET', '/api/auth/suscripcion/{idUsuario}', 'Consulta de la fecha de vencimiento de la suscripción.'],
        ['PUT', '/api/auth/perfil', 'Actualización del perfil de la empresa.'],
        ['PUT', '/api/auth/contrasena', 'Cambio de contraseña del usuario autenticado.'],
        ['POST', '/api/auth/recuperar', 'Envío de enlace de recuperación de contraseña.'],
        ['POST', '/api/auth/restablecer', 'Restablecimiento de contraseña con token de un solo uso.'],
        ['GET', '/api/inventario/{idUsuario}', 'Listado de inventario y resumen de indicadores.'],
        ['POST', '/api/inventario', 'Creación o actualización de un producto del inventario.'],
        ['GET', '/api/productos/buscar', 'Consulta de producto por código de barras o código interno.'],
        ['GET', '/api/categorias', 'Listado de categorías.'],
        ['GET', '/api/unidades', 'Listado de unidades de medida.'],
        ['GET', '/api/ventas/{idUsuario}', 'Listado de ventas del usuario.'],
        ['POST', '/api/ventas', 'Registro de una nueva venta.'],
        ['GET', '/api/reportes/ventas/{idUsuario}', 'Reporte de ventas en JSON.'],
        ['GET', '/api/reportes/ventas/{idUsuario}/pdf', 'Reporte de ventas en PDF.'],
        ['GET', '/api/admin/usuarios', 'Listado administrativo de usuarios.'],
        ['POST', '/api/admin/usuarios', 'Creación de usuario desde el panel administrativo.'],
        ['PUT', '/api/admin/usuarios/{idUsuario}', 'Actualización de datos del usuario.'],
        ['DELETE', '/api/admin/usuarios/{idUsuario}', 'Eliminación de usuario.'],
        ['PUT', '/api/admin/usuarios/{idUsuario}/rol', 'Cambio de rol.'],
        ['PUT', '/api/admin/usuarios/{idUsuario}/estado', 'Cambio de estado.'],
        ['POST', '/api/admin/usuarios/{idUsuario}/suscripcion', 'Ajuste de la suscripción.'],
        ['GET', '/api/admin/roles', 'Listado de roles disponibles.'],
        ['GET', '/api/admin/estados', 'Listado de estados disponibles.'],
    ], [55, 205, CONTENT_W - 260], first_col_bold=False, font='cell_small'))

    s += h1('8. Seguridad, roles y auditoría')
    s.append(p(
        'La seguridad se implementa en el backend y no depende de ocultar opciones en la '
        'interfaz. Cada endpoint protegido debe verificar autenticación y permisos. El '
        'sistema contempla los siguientes controles:'))
    s += d.bullets([
        'Autenticación de usuarios y control de sesión.',
        'Autorización por roles y permisos (Administrador y Usuario operativo).',
        'Restricción de operaciones administrativas y de modificación de precios.',
        'Validación de solicitudes y manejo de errores.',
        'Registro de auditoría de operaciones críticas.',
        'Recomendación de uso obligatorio de HTTPS en producción.',
        'Recuperación de contraseña mediante token aleatorio de un solo uso, con vencimiento de 30 minutos.',
        'Invalidación de tokens anteriores y registro del cambio en auditoría.',
    ])
    s.append(d.table([
        ['Permiso', 'Administrador', 'Usuario'],
        ['INVENTARIO_VER', 'Sí', 'Sí'],
        ['INVENTARIO_ENTRADA', 'Sí', 'Sí'],
        ['VENTA_CREAR', 'Sí', 'Sí'],
        ['VENTA_VER', 'Sí', 'Sí'],
        ['PRODUCTO_CREAR', 'Sí', 'No'],
        ['PRODUCTO_EDITAR', 'Sí', 'No'],
        ['PRODUCTO_ELIMINAR', 'Sí', 'No'],
        ['PRECIO_VER', 'Sí', 'Sí'],
        ['PRECIO_EDITAR', 'Sí', 'No'],
        ['CATEGORIA_ADMIN', 'Sí', 'No'],
        ['PROVEEDOR_ADMIN', 'Sí', 'No'],
        ['USUARIO_ADMIN', 'Sí', 'No'],
        ['REPORTES_VER', 'Sí', 'Según permiso'],
        ['AUDITORIA_VER', 'Sí', 'No'],
        ['CONFIGURACION_ADMIN', 'Sí', 'No'],
    ], [210, 120, CONTENT_W - 330], first_col_bold=True, align_center=[1, 2]))

    s += h1('9. Funcionalidades principales')
    s += d.bullets([
        'Inicio de sesión con correo, contraseña y rol.',
        'Panel de control con indicadores de inventario, stock bajo y movimientos del día.',
        'Gestión de productos, categorías, unidades de medida y códigos de barras.',
        'Registro de entradas y control de existencias.',
        'Registro de ventas y actualización automática del inventario.',
        'Reportes de ventas y exportación a PDF.',
        'Administración de usuarios, roles, estados y suscripciones.',
        'Configuración de perfil, contraseña y tema visual.',
        'Recuperación de contraseña por correo electrónico.',
        'Auditoría de operaciones críticas.',
    ])

    s += h1('10. Marco legal y protección de datos')
    s.append(p(
        'El diseño y la comercialización de InvenPlay deben considerar el marco legal '
        'colombiano aplicable. Las obligaciones concretas dependen de quién sea el '
        'responsable del tratamiento, de los datos tratados y de si la plataforma opera '
        'únicamente como software de gestión o también como plataforma de comercio '
        'electrónico.'))
    s.append(h2('10.1 Protección de datos personales'))
    s.append(p(
        'La norma central es la Ley 1581 de 2012, reglamentada principalmente por el '
        'Decreto 1074 de 2015. El tratamiento debe sujetarse a los principios de '
        'legalidad, finalidad, libertad, veracidad, transparencia, acceso y circulación '
        'restringida, seguridad y confidencialidad.'))
    s += d.bullets([
        'Definir el responsable y los encargados del tratamiento.',
        'Definir qué datos se recolectan y las finalidades.',
        'Obtener la autorización cuando legalmente corresponda.',
        'Informar los derechos de los titulares.',
        'Establecer canales y procedimientos para consultas y reclamos.',
        'Implementar medidas técnicas y organizativas de seguridad.',
        'Permitir actualización, rectificación y supresión cuando proceda.',
        'Controlar el acceso a la información personal.',
    ])
    s.append(h2('10.2 Política de tratamiento de datos'))
    s.append(p(
        'La plataforma debe publicar una Política de Tratamiento de Datos Personales que '
        'incluya, como mínimo: identificación del responsable, datos recolectados, '
        'finalidades, base legal, forma de almacenamiento y protección, encargados o '
        'terceros, derechos de los titulares, procedimiento de consultas y reclamos, '
        'canales de contacto y vigencia. La versión publicada en la aplicación se '
        'encuentra en el archivo <b>Frond/Privacidad.html</b>.'))
    s.append(h2('10.3 Registro Nacional de Bases de Datos (RNBD)'))
    s.append(p(
        'Debe evaluarse, según las características del responsable y las condiciones '
        'legales aplicables, si existe obligación de inscribir las bases de datos en el '
        'Registro Nacional de Bases de Datos administrado por la Superintendencia de '
        'Industria y Comercio. No debe asumirse que toda tienda está automáticamente '
        'obligada.'))
    s.append(h2('10.4 Términos y Condiciones'))
    s.append(p(
        'La plataforma debe disponer de Términos y Condiciones que regulen la '
        'identificación del proveedor, el uso permitido y prohibido, las '
        'responsabilidades de usuarios y administradores, la creación y seguridad de '
        'cuentas, los roles y permisos, la disponibilidad y mantenimiento, la propiedad '
        'intelectual, las condiciones de suspensión o terminación y las limitaciones de '
        'responsabilidad dentro de los límites legales. La versión publicada se '
        'encuentra en <b>Frond/Terminos.html</b>.'))
    s.append(h2('10.5 Ley 527 de 1999'))
    s.append(p(
        'Debe considerarse para mensajes de datos, comercio electrónico, documentos '
        'electrónicos y conservación de información electrónica. El sistema debe '
        'mantener trazabilidad e integridad de los registros electrónicos, incluida la '
        'auditoría de operaciones críticas.'))
    s.append(h2('10.6 Ley 1480 de 2011 - Estatuto del Consumidor'))
    s.append(p(
        'Será especialmente relevante si InvenPlay evoluciona de un sistema interno de '
        'inventario a una plataforma que permita vender directamente productos a '
        'consumidores por Internet. En ese escenario deberán revisarse las obligaciones '
        'de información, comercio electrónico, pagos, entrega, retracto y demás derechos '
        'del consumidor.'))
    s.append(h2('10.7 Facturación electrónica'))
    s.append(p(
        'Registrar una venta dentro del sistema no equivale a emitir una factura '
        'electrónica válida ante la DIAN. Si se incorpora facturación electrónica, deberá '
        'realizarse la integración y el cumplimiento de los requisitos vigentes de la '
        'DIAN. Hasta entonces, el módulo debe denominarse Ventas y no presentarse como '
        'facturación electrónica.'))
    s.append(h2('10.8 Cookies y tecnologías de seguimiento'))
    s.append(p(
        'La versión actual utiliza cookies y almacenamiento local estrictamente '
        'necesarios para la sesión y las preferencias visuales. Si se incorporan '
        'herramientas de analítica, publicidad o seguimiento de terceros, deberá '
        'revisarse su tratamiento y establecerse un mecanismo adecuado de información y '
        'preferencias. La política publicada se encuentra en '
        '<b>Frond/Cookies.html</b>.'))
    s.append(h2('10.9 Normativa de referencia'))
    s.append(d.table([
        ['Norma o tema', 'Relevancia', 'Aplicación'],
        ['Ley 1581 de 2012', 'Fundamental', 'Protección de datos personales.'],
        ['Decreto 1074 de 2015', 'Fundamental', 'Reglamentación de protección de datos.'],
        ['Ley 527 de 1999', 'Importante', 'Mensajes de datos y comercio electrónico.'],
        ['Ley 1480 de 2011', 'Condicional', 'Estatuto del Consumidor y comercio electrónico B2C.'],
        ['Normativa DIAN', 'Condicional', 'Facturación electrónica.'],
        ['Cookies y privacidad', 'Condicional', 'Según tecnologías de seguimiento.'],
        ['RNBD', 'Condicional', 'Inscripción de bases de datos según el responsable.'],
    ], [125, 85, CONTENT_W - 210], first_col_bold=True, font='cell_small'))

    s += h1('11. Términos y Condiciones de uso')
    s.append(p(
        'Los Términos y Condiciones publicados en la plataforma regulan, entre otros, '
        'los siguientes aspectos:'))
    s += d.bullets([
        'Identificación del proveedor de la plataforma.',
        'Objeto, alcance y limitaciones del servicio.',
        'Uso permitido y prohibido.',
        'Responsabilidades de los usuarios y de los administradores.',
        'Creación, seguridad y uso de cuentas.',
        'Roles, permisos y control de acceso.',
        'Disponibilidad, mantenimiento y soporte.',
        'Propiedad intelectual y licencia de uso.',
        'Suspensión, terminación y modificación del servicio.',
        'Limitaciones de responsabilidad dentro de los límites legales.',
        'Ley aplicable y jurisdicción.',
    ])
    s.append(d.callout(
        'La aceptación de los Términos y Condiciones y la autorización de tratamiento de '
        'datos personales deben registrarse de forma separada. El formulario de registro '
        'debe permitir acceder a ambos documentos y dejar evidencia de la fecha, la '
        'versión aceptada y el canal utilizado.',
        'Recomendación de implementación'))

    s += h1('12. Propiedad intelectual, licencia y titularidad')
    s.append(p(
        'InvenPlay es una obra protegida por el derecho de autor. El código fuente, la '
        'arquitectura, la interfaz, los textos, los logotipos y la documentación son '
        'titularidad del autor o del titular de derechos indicado en la portada. El '
        'registro ante la DNDA otorga una prueba de autoría y titularidad, pero no '
        'sustituye los contratos de cesión, licencia o prestación de servicios que '
        'deban suscribirse con clientes, empleados o colaboradores.'))
    s.append(h2('12.1 Licencia de uso a clientes'))
    s.append(p(
        'Cuando InvenPlay se comercialice, se recomienda suscribir un contrato de '
        'licencia de uso que defina: partes, objeto, alcance de la licencia, número de '
        'usuarios o sedes, entrega, precio y forma de pago, soporte, actualizaciones, '
        'propiedad intelectual, confidencialidad, protección de datos, garantías, '
        'limitación de responsabilidad, vigencia, terminación y ley aplicable. Se '
        'incluye una plantilla en '
        '<b>Documentacion/Legal/Contrato_Licencia_Uso_InvenPlay.md</b>.'))
    s.append(h2('12.2 Cesión de derechos'))
    s.append(p(
        'Si el desarrollo se realizó con colaboradores, contratistas o empleados, debe '
        'verificarse que exista una cesión de derechos patrimoniales a favor del titular '
        'que va a registrar o comercializar la obra. La ausencia de esta cesión puede '
        'generar controversias sobre la titularidad.'))
    s.append(h2('12.3 Marcas y signos distintivos'))
    s.append(p(
        'El registro de derechos de autor no protege por sí solo el nombre comercial ni '
        'la marca. Si se va a comercializar con el nombre InvenPlay, se recomienda '
        'verificar su disponibilidad y evaluar el registro de marca ante la '
        'Superintendencia de Industria y Comercio.'))
    s.append(h2('12.4 Software de terceros'))
    s.append(p(
        'El proyecto utiliza componentes de código abierto y servicios de terceros '
        '(Spring Boot, PostgreSQL, ReportLab, Open Food Facts, entre otros). Antes de '
        'comercializar, debe revisarse el cumplimiento de sus licencias y condiciones de '
        'uso, especialmente si se distribuye el software o se ofrece como servicio.'))
    s.append(h2('12.5 Datos de los clientes'))
    s.append(p(
        'Los datos que los clientes ingresan en la plataforma pertenecen a ellos. El '
        'proveedor debe tratarlos conforme a la política de privacidad y a las '
        'instrucciones del cliente, y no debe usarlos para fines distintos sin '
        'autorización.'))
    s.append(h2('12.6 Registro ante la DNDA'))
    s.append(p(
        'El registro de software ante la DNDA se realiza mediante el depósito de la obra '
        'y la documentación requerida. Se recomienda conservar copia del código fuente '
        'en un medio idóneo, la documentación técnica, los datos del autor y del titular '
        'y el comprobante de radicación. Este manual puede utilizarse como soporte '
        'técnico del depósito.'))
    s.append(d.callout(
        'La DNDA no evalúa la originalidad ni la calidad técnica de la obra: verifica '
        'formalmente el depósito. La protección del derecho de autor nace con la '
        'creación de la obra, pero el registro facilita la prueba de autoría y '
        'titularidad.',
        'Naturaleza del registro'))

    s += h1('13. Guía de registro ante la DNDA')
    s += d.numbered([
        'Verificar la titularidad de la obra y contar con la cesión de derechos de todos los colaboradores.',
        'Reunir los datos de identificación del autor y del titular: nombre completo, documento, nacionalidad y domicilio.',
        'Preparar una copia del código fuente en un medio idóneo y la documentación técnica de la obra.',
        'Completar el formulario de registro en el portal de la DNDA y seleccionar la modalidad correspondiente a software.',
        'Adjuntar la documentación técnica, el manual de usuario y los soportes solicitados.',
        'Pagar los derechos de registro cuando corresponda y conservar el comprobante.',
        'Radicar la solicitud y guardar el número de expediente.',
        'Hacer seguimiento al trámite y conservar la constancia de registro.',
        'Archivar una copia completa del expediente junto con la documentación legal y comercial.',
    ])
    s.append(d.callout(
        'Los requisitos, canales y tarifas pueden cambiar. Antes de radicar, consulte la '
        'información vigente en el sitio oficial de la Dirección Nacional de Derecho de '
        'Autor y, si es necesario, apóyese en un abogado especializado.',
        'Verificación previa'))

    s += h1('14. Documentos que debe conservar el titular')
    s += d.bullets([
        'Copia del código fuente y de la documentación técnica de la versión registrada.',
        'Manual técnico y manual de usuario.',
        'Documento de identidad del autor y del titular.',
        'Cesión de derechos de colaboradores, contratistas o empleados.',
        'Contratos de licencia o prestación de servicios suscritos con clientes.',
        'Política de Tratamiento de Datos Personales y Términos y Condiciones publicados.',
        'Registro de aceptación de los documentos legales por parte de los usuarios.',
        'Comprobantes de radicación y registro ante la DNDA.',
        'Registro de marca, si se obtuvo.',
        'Pólizas de seguro, si se contrataron.',
    ])

    s += h1('15. Lista de verificación antes de comercializar')
    s.append(d.table([
        ['Área', 'Verificación', 'Estado'],
        ['DNDA', 'Obra registrada o trámite radicado y soportes archivados.', 'Pendiente'],
        ['Titularidad', 'Cesiones de derechos firmadas por colaboradores.', 'Pendiente'],
        ['Marca', 'Disponibilidad y/o registro de la marca InvenPlay.', 'Pendiente'],
        ['Términos', 'Términos y Condiciones publicados y aceptados en el registro.', 'Pendiente'],
        ['Privacidad', 'Política de Tratamiento de Datos publicada y autorización registrada.', 'Pendiente'],
        ['Cookies', 'Política de Cookies publicada y actualizada.', 'Pendiente'],
        ['Seguridad', 'HTTPS, roles, auditoría y respaldos verificados.', 'Pendiente'],
        ['Datos', 'Inventario de datos, encargados y transferencias documentado.', 'Pendiente'],
        ['RNBD', 'Evaluación de inscripción en el RNBD realizada.', 'Pendiente'],
        ['Contratos', 'Contrato de licencia y soporte listo para clientes.', 'Pendiente'],
        ['Facturación', 'Estado de facturación electrónica y obligaciones DIAN revisadas.', 'Pendiente'],
        ['Consumidor', 'Obligaciones de la Ley 1480 evaluadas si hay venta B2C.', 'Pendiente'],
        ['Revisión legal', 'Documentos revisados por un abogado colombiano.', 'Pendiente'],
    ], [85, CONTENT_W - 165, 80], first_col_bold=True, font='cell_small'))

    s += h1('16. Nota legal')
    s.append(p(
        'Este documento constituye una especificación técnica y una guía inicial de '
        'cumplimiento para el desarrollo y la comercialización del software. No '
        'constituye asesoría jurídica. Antes de publicar comercialmente la plataforma o '
        'utilizarla para tratar datos de terceros, se recomienda validar la versión '
        'definitiva de las políticas y obligaciones aplicables con un profesional '
        'jurídico en Colombia, especialmente en materia de protección de datos, '
        'comercio electrónico, consumidores, propiedad intelectual y facturación '
        'electrónica.'))
    s.append(d.callout(
        'Documento preparado para el registro de obra ante la DNDA. República de '
        'Colombia. Dirección Nacional de Derecho de Autor. 2026.',
        'InvenPlay'))

    return meta, s


def main():
    meta, s = story_build()
    pages = d.build(str(OUTPUT), meta, s)
    print('PDF generado:', OUTPUT)
    print('Páginas:', pages)


if __name__ == '__main__':
    main()
