"""Genera el contrato de prestación de servicios de InvenPlay en Word."""

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

PURPLE = RGBColor(0x4A, 0x19, 0x42)
RED = RGBColor(0xC7, 0x00, 0x39)
GRAY = RGBColor(0x77, 0x77, 0x77)
SOFT = RGBColor(0xFA, 0xF5, 0xF7)

PROVEEDOR = "ANDRÉS IVÁN GONZÁLEZ GUERRERO"
CEDULA = "1.077.294.332"
DIRECCION = "Calle 12 #43-81-1, La Primavera, Colombia"
CORREO = "andresivan0807@gmail.com"
TELEFONO = "+57 324 310 0882"

doc = Document()

# ---------------------------------------------------------------- página
seccion = doc.sections[0]
seccion.page_width = Cm(21)
seccion.page_height = Cm(29.7)
seccion.top_margin = Cm(2.2)
seccion.bottom_margin = Cm(2.2)
seccion.left_margin = Cm(2.4)
seccion.right_margin = Cm(2.4)
seccion.header_distance = Cm(1.1)
seccion.footer_distance = Cm(1.1)
seccion.different_first_page_header_footer = True

# ---------------------------------------------------------------- estilos
normal = doc.styles["Normal"]
normal.font.name = "Calibri"
normal.font.size = Pt(10.5)
normal.paragraph_format.space_after = Pt(6)
normal.paragraph_format.line_spacing = 1.15
normal.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY

for nombre, tamano in (("Heading 1", 12.5), ("Heading 2", 11.5)):
    estilo = doc.styles[nombre]
    estilo.font.name = "Calibri"
    estilo.font.size = Pt(tamano)
    estilo.font.bold = True
    estilo.font.color.rgb = PURPLE
    estilo.paragraph_format.space_before = Pt(14)
    estilo.paragraph_format.space_after = Pt(5)
    estilo.paragraph_format.keep_with_next = True
    estilo.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.LEFT

bullet = doc.styles["List Bullet"]
bullet.font.name = "Calibri"
bullet.font.size = Pt(10.5)
bullet.paragraph_format.space_after = Pt(3)
bullet.paragraph_format.line_spacing = 1.15
bullet.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY


# ---------------------------------------------------------------- utilidades
def par(texto="", *, bold=False, italic=False, size=None, color=None,
        align=WD_ALIGN_PARAGRAPH.JUSTIFY, before=0, after=6, keep=False,
        style=None):
    p = doc.add_paragraph(style=style) if style else doc.add_paragraph()
    if texto:
        run = p.add_run(texto)
        run.bold = bold
        run.italic = italic
        if size:
            run.font.size = Pt(size)
        if color:
            run.font.color.rgb = color
    p.paragraph_format.alignment = align
    p.paragraph_format.space_before = Pt(before)
    p.paragraph_format.space_after = Pt(after)
    p.paragraph_format.line_spacing = 1.15
    p.paragraph_format.keep_with_next = keep
    return p


def mixto(partes, *, align=WD_ALIGN_PARAGRAPH.JUSTIFY, after=6, before=0,
          size=None):
    p = doc.add_paragraph()
    for texto, negrita in partes:
        run = p.add_run(texto)
        run.bold = negrita
        if size:
            run.font.size = Pt(size)
    p.paragraph_format.alignment = align
    p.paragraph_format.space_before = Pt(before)
    p.paragraph_format.space_after = Pt(after)
    p.paragraph_format.line_spacing = 1.15
    return p


def vinetas(textos):
    for texto in textos:
        p = doc.add_paragraph(style="List Bullet")
        p.add_run(texto)


def clausula(titulo, parrafos=(), puntos=()):
    doc.add_heading(titulo, level=1)
    for texto in parrafos:
        par(texto)
    if puntos:
        vinetas(puntos)


def linea_firma(p, ancho=44):
    p.add_run("_" * ancho)


def celda_fondo(cell, hex_color):
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), hex_color)
    cell._tc.get_or_add_tcPr().append(shd)


def borde_inferior(paragraph, color="4A1942", size="8"):
    pPr = paragraph._p.get_or_add_pPr()
    pBdr = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), size)
    bottom.set(qn("w:space"), "4")
    bottom.set(qn("w:color"), color)
    pBdr.append(bottom)
    pPr.append(pBdr)


def campo(p, instruccion):
    run = p.add_run()
    inicio = OxmlElement("w:fldChar")
    inicio.set(qn("w:fldCharType"), "begin")
    texto = OxmlElement("w:instrText")
    texto.set(qn("xml:space"), "preserve")
    texto.text = instruccion
    fin = OxmlElement("w:fldChar")
    fin.set(qn("w:fldCharType"), "end")
    run._r.append(inicio)
    run._r.append(texto)
    run._r.append(fin)
    run.font.size = Pt(8)
    run.font.color.rgb = GRAY


# ---------------------------------------------------------------- encabezado y pie
cabecera = seccion.header.paragraphs[0]
cabecera.text = ""
run = cabecera.add_run("InvenPlay · Contrato de prestación de servicios de software")
run.font.size = Pt(8)
run.font.color.rgb = GRAY
cabecera.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.RIGHT

pie = seccion.footer.paragraphs[0]
pie.text = ""
pie.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = pie.add_run("Página ")
run.font.size = Pt(8)
run.font.color.rgb = GRAY
campo(pie, "PAGE")
run = pie.add_run(" de ")
run.font.size = Pt(8)
run.font.color.rgb = GRAY
campo(pie, "NUMPAGES")

# ---------------------------------------------------------------- título
marca = par("INVENPLAY", bold=True, size=13, color=PURPLE,
            align=WD_ALIGN_PARAGRAPH.CENTER, after=2)
borde_inferior(marca, "C70039", "12")

par("CONTRATO DE PRESTACIÓN DE SERVICIOS DE SOFTWARE", bold=True, size=19,
    color=PURPLE, align=WD_ALIGN_PARAGRAPH.CENTER, before=16, after=4)
par("Plataforma InvenPlay · Inventario, ventas, reportes y gestión de empleados",
    size=10.5, color=GRAY, align=WD_ALIGN_PARAGRAPH.CENTER, after=2)
par("Versión 1.0 · Documento para firma", italic=True, size=9, color=GRAY,
    align=WD_ALIGN_PARAGRAPH.CENTER, after=18)

# ---------------------------------------------------------------- partes
par("Entre los suscritos,", after=8)

mixto([("EL PROVEEDOR: ", True),
       (f"{PROVEEDOR}, persona natural, identificada con cédula de ciudadanía "
        f"No. {CEDULA}, domiciliada en {DIRECCION}, correo electrónico {CORREO} "
        f"y teléfono {TELEFONO}, quien para los efectos de este Contrato se "
        "denominará ", False),
       ("EL PROVEEDOR", True),
       (".", False)], after=8)

mixto([("EL CLIENTE: ", True),
       ("__________________________________________________________________, "
        "identificado con NIT No. ____________________, con domicilio en "
        "__________________________________________________________________, "
        "representado legalmente por ____________________________________________, "
        "identificado con cédula de ciudadanía No. ____________________, correo "
        "electrónico ________________________________ y teléfono "
        "____________________, quien para los efectos de este Contrato se "
        "denominará ", False),
       ("EL CLIENTE", True),
       (".", False)], after=10)

par("Las partes, mayores de edad y con capacidad legal, acuerdan celebrar el "
    "presente Contrato de prestación de servicios de software (en adelante, el "
    "«Contrato»), que se regirá por las cláusulas y anexos siguientes.")

# ---------------------------------------------------------------- consideraciones
doc.add_heading("CONSIDERACIONES", level=1)
vinetas([
    "EL PROVEEDOR es titular y desarrollador de la plataforma InvenPlay, una "
    "aplicación web para la gestión de inventario, ventas, reportes y usuarios "
    "de pequeños y medianos negocios.",
    "EL CLIENTE manifiesta que desea contratar el acceso y uso de la plataforma "
    "para su gestión interna y que cuenta con la capacidad legal, los recursos "
    "y las autorizaciones necesarias para cumplir este Contrato.",
    "Las partes actúan con autonomía e independencia, sin que exista relación "
    "laboral, sociedad, agencia, franquicia o representación entre ellas.",
])

# ---------------------------------------------------------------- cláusulas
clausula("PRIMERA. OBJETO.", [
    "EL PROVEEDOR presta a EL CLIENTE un servicio de acceso y uso de la "
    "plataforma InvenPlay en modalidad de suscripción (software como servicio), "
    "para la gestión de inventario, ventas, reportes, empleados y usuarios de la "
    "empresa de EL CLIENTE, en los términos de este Contrato y del Anexo A.",
    "El servicio se presta en la nube y se accede por navegador web. No incluye "
    "la venta, cesión ni transferencia de la plataforma ni de su código fuente.",
])

clausula("SEGUNDA. ALCANCE DEL SERVICIO.", [
    "El servicio comprende:",
], [
    "Acceso web a los módulos de inventario, ventas, reportes, empleados y "
    "configuración, con los permisos que EL CLIENTE asigne.",
    "Usuarios activos incluidos: ________ (____). Cada persona debe tener su "
    "propia cuenta y la plataforma permite una sola sesión activa por cuenta.",
    "Una (1) empresa o negocio de EL CLIENTE.",
    "Actualizaciones, correcciones y mejoras que EL PROVEEDOR incorpore a la "
    "plataforma, sin que ello implique desarrollos a la medida.",
    "Soporte por correo electrónico en días hábiles, según la cláusula DÉCIMA "
    "PRIMERA.",
    "Respaldos periódicos de la información, según la cláusula DÉCIMA SEGUNDA.",
])
par("No están incluidos, salvo pacto escrito: desarrollos a medida, "
    "integraciones con terceros no descritas, facturación electrónica ante la "
    "DIAN, hardware, conectividad, capacitación presencial, migración de datos "
    "históricos, recuperación de información que EL CLIENTE no haya respaldado, "
    "ni soporte en horarios distintos a los pactados.")

clausula("TERCERA. PRECIO Y FORMA DE PAGO.", [
    "El valor de la suscripción es el que las partes acuerdan y escriben a "
    "continuación al momento de la firma. Los espacios en blanco se completan "
    "con lapicero.",
])

precio = doc.add_table(rows=0, cols=2)
precio.style = "Table Grid"
precio.alignment = WD_TABLE_ALIGNMENT.CENTER
precio.autofit = False

filas_precio = [
    ("Valor de la suscripción", "$ ____________________________________________"),
    ("Valor en letras", "________________________________________________ pesos"),
    ("Periodicidad", "[   ] Mensual      [   ] Trimestral      [   ] Anual"),
    ("Impuestos", "[   ] Incluidos      [   ] No incluidos (IVA ______ %)"),
    ("Primer pago", "$ ____________________  con vencimiento ____ / ____ / ________"),
    ("Medio de pago", "______________________________________________________"),
    ("Día de pago", "____ de cada mes o periodo"),
    ("Usuarios incluidos", "________"),
    ("Vigencia inicial", "________ meses, desde ____ / ____ / ________"),
]

for etiqueta, valor in filas_precio:
    fila = precio.add_row().cells
    fila[0].width = Cm(4.6)
    fila[1].width = Cm(11.6)
    celda_fondo(fila[0], "F7F1F4")
    p0 = fila[0].paragraphs[0]
    r0 = p0.add_run(etiqueta)
    r0.bold = True
    r0.font.size = Pt(9.5)
    p0.paragraph_format.space_after = Pt(1)
    p1 = fila[1].paragraphs[0]
    r1 = p1.add_run(valor)
    r1.font.size = Pt(9.5)
    p1.paragraph_format.space_after = Pt(1)

par("", after=4)
par("El precio se paga por anticipado, dentro de los primeros ____ días de cada "
    "periodo. La mora superior a ____ días faculta a EL PROVEEDOR a suspender el "
    "servicio, sin perjuicio de los intereses moratorios y de las acciones "
    "legales. Los valores no incluyen impuestos, salvo que se indique lo "
    "contrario; los impuestos aplicables correrán por cuenta de EL CLIENTE. "
    "EL PROVEEDOR podrá ajustar el precio una vez al año, previo aviso escrito "
    "con al menos treinta (30) días de anticipación.")

clausula("CUARTA. PLAZO Y RENOVACIÓN.", [
    "La vigencia inicial es de ________ meses contados desde el ____ de "
    "____________ de ________. Al vencimiento, el Contrato se prorroga "
    "automáticamente por periodos iguales, salvo que una de las partes notifique "
    "por escrito a la otra, con al menos treinta (30) días de anticipación, su "
    "intención de no renovar.",
])

clausula("QUINTA. OBLIGACIONES DE EL PROVEEDOR.", [
    "EL PROVEEDOR se obliga a:",
], [
    "Prestar el servicio con diligencia y aplicar medidas razonables de "
    "seguridad técnica y administrativa.",
    "Entregar las credenciales de acceso iniciales y prestar el soporte pactado.",
    "Mantener la plataforma actualizada y corregir las fallas reproducibles que "
    "se le reporten.",
    "Realizar respaldos periódicos de la información, según la cláusula DÉCIMA "
    "SEGUNDA.",
    "Guardar confidencialidad sobre la información de EL CLIENTE.",
    "Tratar los datos personales como encargado, conforme a la cláusula NOVENA.",
    "Informar por escrito los cambios relevantes del servicio o del precio.",
    "Expedir los soportes de pago o facturación cuando corresponda.",
])

clausula("SEXTA. OBLIGACIONES DE EL CLIENTE.", [
    "EL CLIENTE se obliga a:",
], [
    "Pagar el precio y los impuestos en las fechas pactadas.",
    "Usar la plataforma únicamente para su gestión interna y conforme a la ley.",
    "Custodiar sus credenciales y no compartir cuentas ni permitir accesos no "
    "autorizados.",
    "Ingresar información veraz, completa y actualizada, y mantenerla al día.",
    "Contar con las autorizaciones y bases legales para tratar los datos de sus "
    "empleados, clientes y terceros (Ley 1581 de 2012).",
    "No realizar ingeniería inversa, copiar, modificar, distribuir ni revender "
    "la plataforma o su código.",
    "Mantener sus equipos, navegador y conectividad en condiciones adecuadas.",
    "Reportar oportunamente las fallas, los accesos indebidos y los incidentes "
    "de seguridad.",
    "No usar la plataforma para actividades ilícitas, fraudulentas o contrarias "
    "a la ley.",
    "Verificar la información antes de tomar decisiones comerciales, contables "
    "o tributarias.",
])

clausula("SÉPTIMA. USO DEL INVENTARIO Y RESPONSABILIDAD DEL CLIENTE.", [
    "La plataforma InvenPlay es una herramienta de apoyo para la gestión. No "
    "sustituye los conteos físicos, las auditorías, la contabilidad, la "
    "facturación ni las obligaciones tributarias, cambiarias o legales de "
    "EL CLIENTE.",
    "EL CLIENTE es el único responsable de la información que ingresa, modifica "
    "o elimina en la plataforma, así como de su veracidad, exactitud, integridad "
    "y actualización. EL PROVEEDOR no valida, audita ni certifica esa "
    "información.",
    "EL PROVEEDOR no responde por diferencias entre las existencias físicas y "
    "las registradas en el sistema, ni por faltantes, sobrantes, pérdidas, "
    "hurtos, daños, vencimientos, compras, ventas, precios, descuentos, "
    "promociones, ajustes de inventario o decisiones comerciales, contables, "
    "tributarias o de cualquier otra índole que EL CLIENTE o sus empleados "
    "adopten con base en la plataforma.",
    "EL PROVEEDOR no garantiza resultados económicos, utilidades, ahorros, "
    "niveles de venta, rotación de inventario ni el cumplimiento de metas. Los "
    "reportes y proyecciones son estimaciones basadas en la información "
    "ingresada por EL CLIENTE.",
    "EL CLIENTE debe verificar la información antes de usarla y mantener sus "
    "propios controles internos de inventario, facturación y tributación.",
])

clausula("OCTAVA. PROPIEDAD INTELECTUAL.", [
    "La plataforma, su código fuente, arquitectura, diseños, documentación, "
    "marca, logotipos y mejoras son propiedad exclusiva de EL PROVEEDOR. Este "
    "Contrato otorga una licencia de uso limitada, no exclusiva, no transferible "
    "y revocable, únicamente para el uso interno de EL CLIENTE durante la "
    "vigencia.",
    "No se transfieren derechos de propiedad intelectual distintos de la licencia "
    "de uso. EL CLIENTE conserva la propiedad de sus datos y autoriza a "
    "EL PROVEEDOR a tratarlos con la única finalidad de prestar el servicio.",
])

clausula("NOVENA. PROTECCIÓN DE DATOS PERSONALES.", [
    "Las partes cumplirán la Ley 1581 de 2012, el Decreto 1074 de 2015 y demás "
    "normas aplicables. Respecto de los datos de empleados, clientes o terceros "
    "que EL CLIENTE ingrese, EL CLIENTE es el responsable del tratamiento y "
    "EL PROVEEDOR actúa como encargado, siguiendo sus instrucciones y guardando "
    "confidencialidad.",
    "EL PROVEEDOR implementará medidas razonables de seguridad y no usará los "
    "datos para fines distintos a la prestación del servicio. EL CLIENTE declara "
    "contar con las autorizaciones y bases legales necesarias. Las partes "
    "suscribirán el Anexo B, que forma parte de este Contrato.",
    "Los titulares podrán ejercer sus derechos ante EL CLIENTE, quien trasladará "
    "a EL PROVEEDOR las solicitudes que correspondan.",
])

clausula("DÉCIMA. CONFIDENCIALIDAD.", [
    "Cada parte mantendrá en reserva la información confidencial de la otra, "
    "incluida la técnica, comercial, financiera y de negocio, y la usará "
    "únicamente para ejecutar este Contrato. La obligación subsistirá por cinco "
    "(5) años después de la terminación.",
    "No se considera confidencial la información pública, la que la parte ya "
    "conocía legítimamente o la que deba revelarse por orden legal.",
])

clausula("DÉCIMA PRIMERA. DISPONIBILIDAD, SOPORTE Y MANTENIMIENTO.", [
    "EL PROVEEDOR procurará mantener la plataforma disponible de forma continua. "
    "El servicio puede interrumpirse por mantenimiento programado, "
    "actualizaciones, fallas de terceros, de internet, de energía o por fuerza "
    "mayor. No se pacta un nivel de servicio (SLA) específico distinto del de "
    "esta cláusula.",
    "El soporte se presta por correo electrónico a " + CORREO + ", en días "
    "hábiles de lunes a viernes, de 9:00 a 18:00 (hora Colombia), con un tiempo "
    "estimado de respuesta de 24 a 48 horas hábiles.",
    "El soporte no cubre daños causados por uso indebido, modificaciones no "
    "autorizadas, fallas de los equipos o de la red de EL CLIENTE, ni de "
    "terceros.",
])

clausula("DÉCIMA SEGUNDA. RESPALDOS Y PÉRDIDA DE INFORMACIÓN.", [
    "EL PROVEEDOR realizará respaldos periódicos de la información y permitirá "
    "que EL CLIENTE exporte sus datos. EL CLIENTE puede solicitar copias "
    "adicionales y debe conservar copias de su información crítica.",
    "EL PROVEEDOR no responde por la pérdida o alteración de datos derivada de "
    "fuerza mayor, ataques informáticos, fallas de proveedores de infraestructura "
    "o internet, borrado o modificación por parte de EL CLIENTE o sus empleados, "
    "credenciales comprometidas por culpa de EL CLIENTE, o uso de equipos "
    "infectados.",
])

clausula("DÉCIMA TERCERA. LIMITACIÓN DE RESPONSABILIDAD.", [
    "Salvo dolo o culpa grave, la responsabilidad total de EL PROVEEDOR frente a "
    "EL CLIENTE, por cualquier causa relacionada con este Contrato, se limita al "
    "valor efectivamente pagado por EL CLIENTE en los seis (6) meses anteriores "
    "al hecho que origine el reclamo.",
    "EL PROVEEDOR no responde por lucro cesante, daño emergente indirecto, "
    "pérdida de oportunidad, pérdida de datos, interrupción del negocio, "
    "sanciones, perjuicios a terceros, ni por hechos de terceros, fuerza mayor, "
    "internet, energía, equipos, virus o ataques informáticos.",
    "EL PROVEEDOR no responde por el uso que EL CLIENTE o sus empleados hagan de "
    "la plataforma ni por la información que ingresen, modifiquen o eliminen. "
    "EL CLIENTE mantendrá indemne a EL PROVEEDOR frente a reclamaciones de "
    "terceros, incluidas las de sus empleados, clientes o autoridades, derivadas "
    "de sus datos, de su uso o de su incumplimiento.",
])

clausula("DÉCIMA CUARTA. SUSPENSIÓN DEL SERVICIO.", [
    "EL PROVEEDOR podrá suspender el servicio, previa comunicación salvo "
    "urgencia, por: (i) mora en el pago superior a ____ días; (ii) uso indebido o "
    "contrario a la ley; (iii) riesgo de seguridad para el sistema o para otros "
    "clientes; (iv) incumplimiento grave de este Contrato; o (v) orden de "
    "autoridad competente.",
    "La suspensión no genera indemnización ni reembolso y no exonera a EL CLIENTE "
    "de las obligaciones causadas.",
])

clausula("DÉCIMA QUINTA. TERMINACIÓN.", [
    "Cualquiera de las partes podrá terminar el Contrato por mutuo acuerdo, por "
    "incumplimiento grave de la otra parte previa comunicación y plazo de "
    "subsanación de ____ días, por insolvencia o liquidación, o por fuerza mayor "
    "que se prolongue por más de ____ días.",
    "A la terminación, EL CLIENTE deberá cesar el uso de la plataforma y pagar "
    "los valores pendientes. EL PROVEEDOR conservará la información conforme a la "
    "cláusula siguiente.",
])

clausula("DÉCIMA SEXTA. EXPORTACIÓN Y ELIMINACIÓN DE DATOS.", [
    "Dentro de los treinta (30) días siguientes a la terminación, EL CLIENTE podrá "
    "solicitar una exportación de sus datos en formato CSV o Excel. Transcurrido "
    "ese plazo, EL PROVEEDOR podrá eliminarlos de forma segura, salvo que exista "
    "un deber legal de conservación.",
])

clausula("DÉCIMA SÉPTIMA. MODIFICACIONES Y NOTIFICACIONES.", [
    "Cualquier modificación de este Contrato deberá constar por escrito y ser "
    "aceptada por ambas partes. Las notificaciones se enviarán a los correos y "
    "direcciones indicados en el encabezado y se entenderán recibidas el día "
    "hábil siguiente al envío.",
    "EL PROVEEDOR podrá actualizar las condiciones del servicio o el precio; los "
    "cambios de precio se comunicarán con al menos treinta (30) días de "
    "anticipación. Si EL CLIENTE no objeta dentro de los diez (10) días "
    "siguientes, se entenderán aceptados.",
])

clausula("DÉCIMA OCTAVA. CESIÓN Y SUBCONTRATACIÓN.", [
    "Ninguna parte podrá ceder este Contrato sin autorización escrita de la otra, "
    "salvo en caso de fusión, escisión o venta de activos. EL PROVEEDOR podrá "
    "subcontratar servicios de hosting, correo o soporte, manteniendo su "
    "responsabilidad frente a EL CLIENTE.",
])

clausula("DÉCIMA NOVENA. INDEPENDENCIA DE LAS PARTES.", [
    "Este Contrato no crea relación laboral, sociedad, agencia, franquicia ni "
    "representación entre las partes. Cada una asume sus propios costos, "
    "impuestos y obligaciones.",
])

clausula("VIGÉSIMA. LEY APLICABLE Y CONTROVERSIAS.", [
    "Este Contrato se rige por las leyes de la República de Colombia. Las partes "
    "intentarán resolver de buena fe cualquier controversia y, si no lo logran, "
    "acudirán a la conciliación extrajudicial y, en su defecto, a los jueces "
    "competentes del domicilio de EL PROVEEDOR, en ____________________.",
])

clausula("VIGÉSIMA PRIMERA. DISPOSICIONES GENERALES.", [
    "Integridad: este Contrato y sus anexos constituyen el acuerdo completo entre "
    "las partes y reemplazan cualquier acuerdo anterior sobre el mismo objeto.",
    "Invalidez parcial: si alguna cláusula resultara inválida, las demás "
    "conservarán su vigencia.",
    "Títulos: los títulos son solo informativos y no afectan la interpretación.",
    "Idioma y ejemplares: el Contrato se firma en español, en dos (2) ejemplares "
    "de igual valor.",
    "Firma electrónica: las partes podrán firmar por medios electrónicos conforme "
    "a la Ley 527 de 1999.",
])

# ---------------------------------------------------------------- anexo A
doc.add_page_break()
doc.add_heading("ANEXO A. DESCRIPCIÓN DEL SERVICIO", level=1)
par("El servicio contratado incluye los siguientes módulos y componentes:")

anexo = doc.add_table(rows=1, cols=3)
anexo.style = "Table Grid"
anexo.autofit = False
encabezados = anexo.rows[0].cells
for i, texto in enumerate(("Módulo o componente", "Incluido", "Observaciones")):
    encabezados[i].width = Cm(6.2 if i == 0 else 2.6 if i == 1 else 7.0)
    celda_fondo(encabezados[i], "4A1942")
    p = encabezados[i].paragraphs[0]
    r = p.add_run(texto)
    r.bold = True
    r.font.color.rgb = RGBColor(0xFF, 0xFF, 0xFF)
    r.font.size = Pt(9.5)

filas_anexo = [
    ("Inventario: productos, stock, categorías, unidades, códigos y códigos de barras", "Sí", ""),
    ("Ventas: registro, historial, totales y descuento de stock", "Sí", ""),
    ("Reportes: ventas del periodo, productos y categorías, PDF", "Sí", ""),
    ("Empleados y usuarios: cuentas, roles y estados", "Sí", ""),
    ("Configuración: perfil, contraseña, suscripción y temas", "Sí", ""),
    ("Facturación electrónica ante la DIAN", "No", "Requiere acuerdo aparte"),
    ("Integraciones con terceros", "No", "Requiere acuerdo aparte"),
    ("Aplicación móvil nativa", "No", "No existe"),
    ("Migración de datos históricos", "No", "Requiere acuerdo aparte"),
]

for modulo, incluido, observaciones in filas_anexo:
    celdas = anexo.add_row().cells
    celdas[0].width = Cm(6.2)
    celdas[1].width = Cm(2.6)
    celdas[2].width = Cm(7.0)
    for celda, texto in zip(celdas, (modulo, incluido, observaciones)):
        p = celda.paragraphs[0]
        r = p.add_run(texto)
        r.font.size = Pt(9.5)
        p.paragraph_format.space_after = Pt(1)

# ---------------------------------------------------------------- anexo B
doc.add_heading("ANEXO B. TRATAMIENTO DE DATOS PERSONALES", level=1)
par("Como parte de este Contrato, las partes acuerdan:")
vinetas([
    "Finalidad: prestar el servicio de gestión de inventario, ventas, reportes y "
    "usuarios, incluida la atención de soporte y el envío de comunicaciones "
    "relacionadas con el servicio.",
    "Datos tratados: nombre, correo, teléfono, documento, dirección, rol, "
    "credenciales (almacenadas con hash) y la información de inventario y ventas "
    "que EL CLIENTE ingrese.",
    "Responsable y encargado: EL CLIENTE es responsable de los datos de sus "
    "empleados y clientes; EL PROVEEDOR actúa como encargado y sigue sus "
    "instrucciones.",
    "Seguridad: contraseñas con hash, sesiones con cookies HttpOnly, control de "
    "acceso por roles, registro de auditoría y respaldos.",
    "Derechos de los titulares: acceso, corrección, supresión y revocatoria, "
    "ante EL CLIENTE, quien trasladará las solicitudes a EL PROVEEDOR.",
    "Incidentes: EL PROVEEDOR informará a EL CLIENTE los incidentes de seguridad "
    "que afecten sus datos, dentro de un plazo razonable.",
])

# ---------------------------------------------------------------- firmas
doc.add_page_break()
par("En señal de aceptación, las partes firman el presente Contrato.", after=10)
par("Lugar y fecha: ________________________________, ____ de ________________ de ________.",
    after=26)

firmas = doc.add_table(rows=1, cols=2)
firmas.autofit = False
izq, der = firmas.rows[0].cells
izq.width = Cm(8.4)
der.width = Cm(8.4)

for celda, titulo, nombre, documento in (
    (izq, "EL PROVEEDOR", PROVEEDOR, "C.C. " + CEDULA),
    (der, "EL CLIENTE", "______________________________", "C.C./NIT. ____________________"),
):
    p = celda.paragraphs[0]
    r = p.add_run(titulo)
    r.bold = True
    r.font.size = Pt(10.5)
    p.paragraph_format.space_after = Pt(34)

    p = celda.add_paragraph()
    p.add_run("_" * 42)
    p.paragraph_format.space_after = Pt(4)

    p = celda.add_paragraph()
    r = p.add_run(nombre)
    r.bold = True
    r.font.size = Pt(10)
    p.paragraph_format.space_after = Pt(2)

    p = celda.add_paragraph()
    p.add_run(documento).font.size = Pt(10)
    p.paragraph_format.space_after = Pt(2)

    p = celda.add_paragraph()
    p.add_run("Representante legal").font.size = Pt(10)
    p.paragraph_format.space_after = Pt(2)

    p = celda.add_paragraph()
    p.add_run("Fecha: ____ / ____ / ________").font.size = Pt(10)

par("", after=14)
par("Las partes declaran haber leído y aceptado las cláusulas de este Contrato, "
    "incluidas las limitaciones de responsabilidad y las obligaciones sobre el "
    "uso de la información.", italic=True, size=9, color=GRAY)

# ---------------------------------------------------------------- guardar
ruta = "Documentacion/Legal/Contrato_Prestacion_Servicios_InvenPlay.docx"
doc.save(ruta)
print("Documento guardado en:", ruta)
