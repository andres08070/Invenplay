# -*- coding: utf-8 -*-
"""
Utilidades de maquetación para los documentos de registro de InvenPlay
ante la Dirección Nacional de Derecho de Autor (DNDA).

Genera PDF A4 con portada, encabezado, pie con numeración, tablas,
cajas de aviso, diagramas simples y bloques de código con numeración
de líneas.
"""

import datetime
from xml.sax.saxutils import escape

from reportlab.lib.pagesizes import A4
from reportlab.lib.colors import HexColor, Color
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.enums import TA_LEFT, TA_CENTER, TA_JUSTIFY
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfgen import canvas
from reportlab.platypus import (
    BaseDocTemplate, PageTemplate, Frame, Paragraph, Spacer, Table, TableStyle,
    PageBreak, Flowable, CondPageBreak, KeepTogether,
)
from reportlab.platypus.flowables import HRFlowable
from reportlab.platypus.tableofcontents import TableOfContents

# ----------------------------------------------------------------------------
# Paleta y tipografías
# ----------------------------------------------------------------------------
PURPLE = HexColor('#4A1942')
MAGENTA = HexColor('#8B1A4A')
RED = HexColor('#C70039')
ORANGE = HexColor('#FF6B35')
YELLOW = HexColor('#FFC300')
GOLD_DARK = HexColor('#B24A1F')
INK = HexColor('#2E2230')
MUTED = HexColor('#7A6A76')
LINE = HexColor('#E8D5E0')
SOFT = HexColor('#FBF6F9')
SOFT2 = HexColor('#F4EAF0')
WHITE = HexColor('#FFFFFF')
CODE_INK = HexColor('#241B26')
CODE_NUM = HexColor('#B49CAB')
GREEN = HexColor('#1E7E34')

FONT_DIR = r'C:\Windows\Fonts'
pdfmetrics.registerFont(TTFont('UI', FONT_DIR + r'\segoeui.ttf'))
pdfmetrics.registerFont(TTFont('UI-B', FONT_DIR + r'\segoeuib.ttf'))
pdfmetrics.registerFont(TTFont('UI-I', FONT_DIR + r'\segoeuii.ttf'))
pdfmetrics.registerFont(TTFont('UI-BI', FONT_DIR + r'\segoeuiz.ttf'))
pdfmetrics.registerFontFamily('UI', normal='UI', bold='UI-B',
                              italic='UI-I', boldItalic='UI-BI')
pdfmetrics.registerFont(TTFont('Mono', FONT_DIR + r'\consola.ttf'))
pdfmetrics.registerFont(TTFont('Mono-B', FONT_DIR + r'\consolab.ttf'))

PAGE_W, PAGE_H = A4
MARGIN_L = 52
MARGIN_R = 52
MARGIN_T = 64
MARGIN_B = 52
CONTENT_W = PAGE_W - MARGIN_L - MARGIN_R

STYLES = {}


def init_styles():
    STYLES['body'] = ParagraphStyle(
        'body', fontName='UI', fontSize=9.7, leading=14.6, textColor=INK,
        alignment=TA_JUSTIFY, spaceAfter=7)
    STYLES['body_left'] = ParagraphStyle(
        'body_left', parent=STYLES['body'], alignment=TA_LEFT)
    STYLES['lead'] = ParagraphStyle(
        'lead', fontName='UI', fontSize=10.6, leading=16.4, textColor=HexColor('#4B3A4A'),
        alignment=TA_JUSTIFY, spaceAfter=10)
    STYLES['h1'] = ParagraphStyle(
        'h1', fontName='UI-B', fontSize=15.5, leading=19, textColor=PURPLE,
        spaceBefore=14, spaceAfter=4)
    STYLES['h2'] = ParagraphStyle(
        'h2', fontName='UI-B', fontSize=11.4, leading=15, textColor=MAGENTA,
        spaceBefore=11, spaceAfter=4)
    STYLES['h3'] = ParagraphStyle(
        'h3', fontName='UI-B', fontSize=9.9, leading=13.5, textColor=PURPLE,
        spaceBefore=8, spaceAfter=3)
    STYLES['bullet'] = ParagraphStyle(
        'bullet', parent=STYLES['body'], leftIndent=15, bulletIndent=4,
        spaceAfter=3.5)
    STYLES['cell'] = ParagraphStyle(
        'cell', fontName='UI', fontSize=8.3, leading=11.2, textColor=INK)
    STYLES['cell_b'] = ParagraphStyle(
        'cell_b', fontName='UI-B', fontSize=8.3, leading=11.2, textColor=WHITE)
    STYLES['cell_small'] = ParagraphStyle(
        'cell_small', fontName='UI', fontSize=7.7, leading=10.2, textColor=INK)
    STYLES['cell_mono'] = ParagraphStyle(
        'cell_mono', fontName='Mono', fontSize=7.4, leading=10, textColor=INK)
    STYLES['note'] = ParagraphStyle(
        'note', fontName='UI', fontSize=8.8, leading=12.6, textColor=HexColor('#5A4657'))
    STYLES['note_b'] = ParagraphStyle(
        'note_b', fontName='UI-B', fontSize=8.8, leading=12.6, textColor=PURPLE)
    STYLES['toc0'] = ParagraphStyle(
        'toc0', fontName='UI-B', fontSize=9.8, leading=18, textColor=PURPLE,
        spaceBefore=3)
    STYLES['toc1'] = ParagraphStyle(
        'toc1', fontName='UI', fontSize=8.4, leading=13.2, leftIndent=14,
        textColor=INK)
    STYLES['cover_desc'] = ParagraphStyle(
        'cover_desc', fontName='UI', fontSize=10.2, leading=15.6,
        textColor=HexColor('#5A4657'), alignment=TA_LEFT)


init_styles()


def P(text, style='body'):
    return Paragraph(text, STYLES[style])


def h1(text, toc=True):
    p = Paragraph(escape(text), STYLES['h1'])
    if toc:
        p._toc_level = 0
        p._toc_text = text
    return [p, HRFlowable(width='100%', thickness=1.1, color=YELLOW,
                          spaceBefore=1, spaceAfter=9)]


def h2(text, toc=True):
    p = Paragraph(escape(text), STYLES['h2'])
    if toc:
        p._toc_level = 1
        p._toc_text = text
    return p


def bullets(items):
    return [Paragraph(escape(item), STYLES['bullet'], bulletText='•')
            for item in items]


def numbered(items):
    return [Paragraph(escape(item), STYLES['bullet'], bulletText='%d.' % (i + 1))
            for i, item in enumerate(items)]


def spacer(h=6):
    return Spacer(1, h)


def callout(text, title=None, color=ORANGE, background=SOFT):
    """Caja de aviso con borde izquierdo de color."""
    content = []
    if title:
        content.append(Paragraph(escape(title), STYLES['note_b']))
        content.append(Spacer(1, 2))
    content.append(Paragraph(text, STYLES['note']))
    t = Table([[content]], colWidths=[CONTENT_W])
    t.setStyle(TableStyle([
        ('BACKGROUND', (0, 0), (-1, -1), background),
        ('LINEBEFORE', (0, 0), (0, -1), 3.2, color),
        ('LEFTPADDING', (0, 0), (-1, -1), 10),
        ('RIGHTPADDING', (0, 0), (-1, -1), 10),
        ('TOPPADDING', (0, 0), (-1, -1), 8),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 8),
    ]))
    return t


def table(rows, widths, header=True, font='cell', align_center=None,
          first_col_bold=False, zebra=True):
    """Tabla con celdas que se ajustan solas. `rows` es lista de listas."""
    data = []
    for r, row in enumerate(rows):
        out = []
        for c, cell in enumerate(row):
            if isinstance(cell, Paragraph):
                out.append(cell)
            else:
                style = 'cell_b' if (header and r == 0) else font
                out.append(Paragraph(str(cell), STYLES[style]))
        data.append(out)

    t = Table(data, colWidths=widths, repeatRows=1 if header else 0)
    style = [
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
        ('LEFTPADDING', (0, 0), (-1, -1), 6),
        ('RIGHTPADDING', (0, 0), (-1, -1), 6),
        ('TOPPADDING', (0, 0), (-1, -1), 4.2),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 4.2),
        ('LINEBELOW', (0, 0), (-1, -1), 0.35, LINE),
        ('BOX', (0, 0), (-1, -1), 0.5, LINE),
    ]
    if header:
        style += [
            ('BACKGROUND', (0, 0), (-1, 0), PURPLE),
            ('LINEBELOW', (0, 0), (-1, 0), 0.8, PURPLE),
        ]
        if zebra:
            for i in range(1, len(rows)):
                if i % 2 == 0:
                    style.append(('BACKGROUND', (0, i), (-1, i), SOFT))
    if align_center:
        for col in align_center:
            style.append(('ALIGN', (col, 0), (col, -1), 'CENTER'))
    if first_col_bold:
        style.append(('FONTNAME', (0, 1 if header else 0), (0, -1), 'UI-B'))
    t.setStyle(TableStyle(style))
    return t


def kpi_row(items):
    """Fila de indicadores: lista de (valor, etiqueta)."""
    cells = []
    for value, label in items:
        cells.append([
            Paragraph('<font size="20" color="#4A1942"><b>%s</b></font>' % escape(str(value)),
                      ParagraphStyle('kpi', fontName='UI-B', fontSize=20, leading=24)),
            Paragraph(escape(label), ParagraphStyle(
                'kpi_l', fontName='UI', fontSize=7.6, leading=10, textColor=MUTED)),
        ])
    t = Table([cells], colWidths=[CONTENT_W / len(items)] * len(items))
    t.setStyle(TableStyle([
        ('BACKGROUND', (0, 0), (-1, -1), SOFT),
        ('BOX', (0, 0), (-1, -1), 0.5, LINE),
        ('INNERGRID', (0, 0), (-1, -1), 0.5, LINE),
        ('VALIGN', (0, 0), (-1, -1), 'MIDDLE'),
        ('TOPPADDING', (0, 0), (-1, -1), 10),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 10),
        ('LEFTPADDING', (0, 0), (-1, -1), 12),
    ]))
    return t


def toc():
    t = TableOfContents()
    t.levelStyles = [STYLES['toc0'], STYLES['toc1']]
    t.dotsMinLevel = 1
    return t


# ----------------------------------------------------------------------------
# Bloques de código con numeración de líneas
# ----------------------------------------------------------------------------
class CodeBlock(Flowable):
    def __init__(self, lines, size=7.15, leading=8.9, gutter=27, indent=6,
                 background=None, pad=0):
        Flowable.__init__(self)
        self._lines = lines          # lista de (numero, texto)
        self.size = size
        self.leading = leading
        self.gutter = gutter
        self.indent = indent
        self.background = background
        self.pad = pad
        self.width = CONTENT_W
        self.height = len(lines) * leading + pad * 2

    def wrap(self, availWidth, availHeight):
        self.width = availWidth
        self.height = len(self._lines) * self.leading + self.pad * 2
        return self.width, self.height

    def draw(self):
        c = self.canv
        if self.background is not None:
            c.setFillColor(self.background)
            c.rect(0, 0, self.width, self.height, stroke=0, fill=1)
        y = self.height - self.pad
        for num, text in self._lines:
            y -= self.leading
            if self.gutter:
                c.setFont('Mono', self.size)
                c.setFillColor(CODE_NUM)
                c.drawRightString(self.gutter, y + 1.3, str(num))
            c.setFont('Mono', self.size)
            c.setFillColor(CODE_INK)
            c.drawString(self.gutter + self.indent, y + 1.3, text)

    def split(self, availWidth, availHeight):
        if self.height <= availHeight:
            return [self]
        count = int((availHeight - self.pad * 2) // self.leading)
        if count <= 0:
            return []
        head = CodeBlock(self._lines[:count], self.size, self.leading,
                         self.gutter, self.indent, self.background, self.pad)
        tail = CodeBlock(self._lines[count:], self.size, self.leading,
                         self.gutter, self.indent, self.background, self.pad)
        return [head, tail]


# ----------------------------------------------------------------------------
# Portada
# ----------------------------------------------------------------------------
def _wave(c, y0, amp, color, alpha, phase=0.0):
    c.saveState()
    c.setFillColor(color)
    c.setFillAlpha(alpha)
    p = c.beginPath()
    p.moveTo(0, y0)
    p.curveTo(PAGE_W * 0.18, y0 + amp, PAGE_W * 0.34, y0 - amp * 0.5,
              PAGE_W * 0.52, y0 + amp * 0.35 + phase)
    p.curveTo(PAGE_W * 0.70, y0 + amp * 1.0, PAGE_W * 0.86, y0 - amp * 0.35,
              PAGE_W, y0 + amp * 0.25)
    p.lineTo(PAGE_W, y0 - 30)
    p.lineTo(0, y0 - 30)
    p.close()
    c.drawPath(p, stroke=0, fill=1)
    c.restoreState()


def draw_cover(c, meta):
    band = 306
    top = PAGE_H
    bottom = PAGE_H - band

    c.saveState()
    # Banda superior con degradado
    clip = c.beginPath()
    clip.rect(0, bottom, PAGE_W, band)
    c.clipPath(clip, stroke=0, fill=0)
    c.linearGradient(0, top, 0, bottom, (PURPLE, MAGENTA, RED), (0, 0.52, 1),
                     extend=True)

    # Sol
    c.setFillColor(YELLOW)
    c.setFillAlpha(0.92)
    c.circle(PAGE_W - 88, top - 74, 42, stroke=0, fill=1)
    c.setFillAlpha(0.16)
    c.circle(PAGE_W - 88, top - 74, 74, stroke=0, fill=1)

    # Ondas
    _wave(c, bottom + 4, 16, ORANGE, 0.30, 2)
    _wave(c, bottom + 2, 12, YELLOW, 0.22, -1)
    _wave(c, bottom + 1, 8, MAGENTA, 0.25, 0)
    c.restoreState()

    # Encabezado institucional
    c.setFillColor(YELLOW)
    c.setFont('UI-B', 8.2)
    c.drawString(MARGIN_L, top - 58,
                 'DIRECCIÓN NACIONAL DE DERECHO DE AUTOR  ·  COLOMBIA')

    # Nombre de la obra
    c.setFillColor(WHITE)
    c.setFont('UI-B', 44)
    c.drawString(MARGIN_L, top - 138, 'InvenPlay')
    c.setFont('UI', 12.2)
    c.setFillColor(HexColor('#FBE3EE'))
    c.drawString(MARGIN_L + 1, top - 165,
                 'Sistema de gestión de inventario, ventas y suscripciones')

    # Etiqueta del documento
    c.setFont('UI-B', 8.6)
    c.setFillColor(GOLD_DARK)
    c.drawString(MARGIN_L, bottom - 38, meta['kind'].upper())

    # Título del documento
    title = Paragraph(meta['title'], ParagraphStyle(
        'cover_title', fontName='UI-B', fontSize=24, leading=29, textColor=PURPLE))
    w, h = title.wrap(CONTENT_W - 10, 200)
    title.drawOn(c, MARGIN_L, bottom - 52 - h)

    # Descripción
    desc = Paragraph(meta['description'], STYLES['cover_desc'])
    dw, dh = desc.wrap(CONTENT_W - 90, 200)
    desc.drawOn(c, MARGIN_L, bottom - 66 - h - dh)

    # Tabla de metadatos
    rows = [
        ['Obra', 'InvenPlay — sistema de gestión de inventario y ventas'],
        ['Tipo de obra', 'Programa de computador (soporte lógico)'],
        ['Versión', '1.0'],
        ['Año de creación', '2026'],
        ['Autor', 'Andrés Iván González Guerrero (persona natural)'],
        ['Documento de identidad', 'C.C. 1077294332'],
        ['Titular de derechos', 'Andrés Iván González Guerrero (persona natural)'],
        ['Contacto', 'andresivan0807@gmail.com'],
        ['Domicilio', 'Calle 12 #43-81-1, La Primavera, Colombia'],
        ['Teléfono', '+57 324 310 0882'],
        ['Documento', meta['label']],
        ['Fecha de generación', meta['date']],
    ]
    data = [[Paragraph('<b>%s</b>' % escape(k), ParagraphStyle(
        'mk', fontName='UI-B', fontSize=8.2, leading=10.8, textColor=PURPLE)),
        Paragraph(escape(v), ParagraphStyle(
            'mv', fontName='UI', fontSize=8.2, leading=10.8, textColor=INK))]
        for k, v in rows]
    t = Table(data, colWidths=[118, CONTENT_W - 118])
    t.setStyle(TableStyle([
        ('VALIGN', (0, 0), (-1, -1), 'TOP'),
        ('LINEBELOW', (0, 0), (-1, -1), 0.4, LINE),
        ('TOPPADDING', (0, 0), (-1, -1), 5.2),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 5.2),
        ('LEFTPADDING', (0, 0), (0, -1), 0),
    ]))
    tw, th = t.wrap(CONTENT_W, 300)
    t.drawOn(c, MARGIN_L, 168)

    # Pie de portada
    c.setStrokeColor(YELLOW)
    c.setLineWidth(2)
    c.line(MARGIN_L, 132, MARGIN_L + 46, 132)
    c.setFillColor(MUTED)
    c.setFont('UI', 7.6)
    c.drawString(MARGIN_L, 116,
                 'Documento preparado para el registro de obra ante la DNDA.')
    c.drawString(MARGIN_L, 105,
                 'República de Colombia · Dirección Nacional de Derecho de Autor · 2026')


def draw_running(c, meta):
    c.saveState()
    c.setStrokeColor(LINE)
    c.setLineWidth(0.6)
    c.line(MARGIN_L, PAGE_H - 48, PAGE_W - MARGIN_R, PAGE_H - 48)
    c.setFont('UI', 7.5)
    c.setFillColor(MUTED)
    c.drawString(MARGIN_L, PAGE_H - 42, 'InvenPlay  ·  ' + meta['short'])
    c.drawRightString(PAGE_W - MARGIN_R, PAGE_H - 42,
                      'Registro de obra ante la DNDA')
    c.restoreState()


class NumberedCanvas(canvas.Canvas):
    """Canvas que numera las páginas al final, cuando ya conoce el total."""

    meta = None

    def __init__(self, *args, **kwargs):
        canvas.Canvas.__init__(self, *args, **kwargs)
        self._saved_page_states = []

    def showPage(self):
        self._saved_page_states.append(dict(self.__dict__))
        self._startPage()

    def save(self):
        total = len(self._saved_page_states)
        for state in self._saved_page_states:
            self.__dict__.update(state)
            if self._pageNumber > 1:
                self._draw_footer(total)
            canvas.Canvas.showPage(self)
        canvas.Canvas.save(self)

    def _draw_footer(self, total):
        self.saveState()
        self.setStrokeColor(LINE)
        self.setLineWidth(0.6)
        self.line(MARGIN_L, 40, PAGE_W - MARGIN_R, 40)
        self.setFont('UI', 7.5)
        self.setFillColor(MUTED)
        self.drawString(MARGIN_L, 29, self.meta['footer_left'])
        self.drawRightString(PAGE_W - MARGIN_R, 29,
                             'Página %d de %d' % (self._pageNumber, total))
        self.restoreState()


class Doc(BaseDocTemplate):
    def __init__(self, filename, meta):
        BaseDocTemplate.__init__(
            self, filename, pagesize=A4,
            leftMargin=MARGIN_L, rightMargin=MARGIN_R,
            topMargin=MARGIN_T, bottomMargin=MARGIN_B,
            title=meta['pdf_title'], author='Andrés Iván González Guerrero',
            subject=meta['kind'], creator='InvenPlay · Generador de documentos DNDA',
            keywords='InvenPlay, software, DNDA, derecho de autor, Colombia')
        self.meta = meta
        frame = Frame(self.leftMargin, self.bottomMargin, self.width, self.height,
                      id='body', leftPadding=0, rightPadding=0,
                      topPadding=0, bottomPadding=0)
        self.addPageTemplates([PageTemplate(id='main', frames=[frame],
                                            onPage=self._on_page)])
        self._outline = 0
        self._cur_level = 0

    def _on_page(self, canv, doc):
        if doc.page == 1:
            draw_cover(canv, self.meta)
        else:
            draw_running(canv, self.meta)

    def afterFlowable(self, flowable):
        level = getattr(flowable, '_toc_level', None)
        if level is None:
            return
        text = getattr(flowable, '_toc_text', '')
        key = 'sec%d' % self._outline
        self._outline += 1
        self.canv.bookmarkPage(key)
        lvl = min(level, self._cur_level + 1)
        self._cur_level = lvl
        try:
            self.canv.addOutlineEntry(text, key, level=lvl, closed=(lvl > 0))
        except Exception:
            pass
        self.notify('TOCEntry', (level, text, self.page))


def build(filename, meta, story):
    doc = Doc(filename, meta)
    NumberedCanvas.meta = meta
    story = [PageBreak()] + list(story)
    doc.multiBuild(story, canvasmaker=NumberedCanvas)
    return doc.page


def today_es():
    meses = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio',
             'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre']
    d = datetime.date.today()
    return '%d de %s de %d' % (d.day, meses[d.month - 1], d.year)


def meta_base(kind, title, short, label, description, pdf_title):
    return {
        'kind': kind,
        'title': title,
        'short': short,
        'label': label,
        'description': description,
        'pdf_title': pdf_title,
        'date': today_es(),
        'footer_left': 'InvenPlay · ' + short + ' · ' + today_es(),
    }
