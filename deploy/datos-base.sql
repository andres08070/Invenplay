-- ============================================================
-- InvenPlay - Datos base (catalogos)
-- ------------------------------------------------------------
-- Carga los catalogos que la aplicacion necesita para funcionar:
-- roles, estados, unidades de medida y categorias.
-- Es idempotente: si el registro ya existe (por nombre) no hace
-- nada, asi que se puede ejecutar sobre una base con datos.
--
--   psql -U postgres -d invenplay -f deploy/datos-base.sql
--
-- No crea cuentas de usuario. La cuenta de administrador se crea
-- aparte, con el hash BCrypt correspondiente (ver README).
-- ============================================================

BEGIN;
INSERT INTO public.roles (id_rol, nombre, descripcion) VALUES (1, 'Administrador', 'Control total del sistema') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.roles (id_rol, nombre, descripcion) VALUES (2, 'Empresa', 'Gestiona su propio inventario') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.roles (id_rol, nombre, descripcion) VALUES (3, 'Empleado', 'Consulta y edita inventario con permisos limitados') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.roles (id_rol, nombre, descripcion) VALUES (4, 'Vendedor', 'Registra ventas y consulta reportes; no gestiona inventario') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.estados (id_estado, nombre, descripcion) VALUES (1, 'Activo', 'Registro activo y disponible') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.estados (id_estado, nombre, descripcion) VALUES (2, 'Inactivo', 'Registro deshabilitado') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.estados (id_estado, nombre, descripcion) VALUES (3, 'Agotado', 'Producto sin existencias') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.estados (id_estado, nombre, descripcion) VALUES (4, 'Descontinuado', 'Producto que ya no se maneja') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (1, 'Unidad', 'und', 'false') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (2, 'Caja', 'caja', 'false') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (3, 'Paquete', 'paq', 'false') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (4, 'Docena', 'doc', 'false') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (5, 'Bolsa', 'bolsa', 'false') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (6, 'Bulto', 'bulto', 'false') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (7, 'Kilogramo', 'kg', 'true') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (8, 'Gramo', 'g', 'true') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (9, 'Libra', 'lb', 'true') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (10, 'Litro', 'L', 'true') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (11, 'Mililitro', 'ml', 'true') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.unidades_medida (id_unidad, nombre, abreviatura, permite_decimales) VALUES (12, 'Metro', 'm', 'true') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (1, 'Alimentos', 'Productos de consumo alimenticio') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (2, 'Bebidas', 'Bebidas y líquidos') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (3, 'Aseo y limpieza', 'Productos de aseo para el hogar') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (4, 'Cuidado personal', 'Higiene y cuidado personal') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (5, 'Hogar', 'Artículos para el hogar') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (6, 'Electrodomésticos', 'Electrodomésticos y accesorios') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (7, 'Tecnología', 'Equipos y accesorios tecnológicos') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (8, 'Ropa y calzado', 'Prendas de vestir y calzado') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (9, 'Papelería', 'Útiles escolares y de oficina') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (10, 'Juguetes', 'Juguetes y entretenimiento') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (11, 'Ferretería', 'Herramientas y materiales') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (12, 'Deportes', 'Artículos deportivos') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (13, 'Mascotas', 'Alimentos y accesorios para mascotas') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (14, 'Salud', 'Medicamentos y productos de salud') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (15, 'Otros', 'Productos que no encajan en otra categoría') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (16, 'Alimento para animales', 'Concentrados, purina y forrajes para animales') ON CONFLICT (nombre) DO NOTHING;
INSERT INTO public.categorias (id_categoria, nombre, descripcion) VALUES (17, 'Animales', 'Pollos de engorde, aves y animales vivos') ON CONFLICT (nombre) DO NOTHING;
-- Las secuencias quedan despues del id mas alto insertado.
SELECT setval(pg_get_serial_sequence('public.roles', 'id_rol'),
              GREATEST((SELECT COALESCE(max(id_rol), 1) FROM public.roles), 1), true);
SELECT setval(pg_get_serial_sequence('public.estados', 'id_estado'),
              GREATEST((SELECT COALESCE(max(id_estado), 1) FROM public.estados), 1), true);
SELECT setval(pg_get_serial_sequence('public.unidades_medida', 'id_unidad'),
              GREATEST((SELECT COALESCE(max(id_unidad), 1) FROM public.unidades_medida), 1), true);
SELECT setval(pg_get_serial_sequence('public.categorias', 'id_categoria'),
              GREATEST((SELECT COALESCE(max(id_categoria), 1) FROM public.categorias), 1), true);

COMMIT;

-- ============================================================
-- Verificacion
-- ============================================================
SELECT 'roles' AS catalogo, count(*) FROM public.roles
UNION ALL SELECT 'estados', count(*) FROM public.estados
UNION ALL SELECT 'unidades_medida', count(*) FROM public.unidades_medida
UNION ALL SELECT 'categorias', count(*) FROM public.categorias;