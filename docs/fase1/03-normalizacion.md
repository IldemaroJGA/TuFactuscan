# Fase 1 · Normalización de la base de datos

| Dato | Valor |
| --- | --- |
| Esquema analizado | `database/01_schema.sql` (MySQL 8) |
| Fecha del análisis | 07/12/2026 |
| Resultado | En **tercera forma normal (3FN)**, con cuatro redundancias deliberadas y justificadas |

## Tablas analizadas

| Tabla | Qué guarda | Clave primaria | Otras claves candidatas |
| --- | --- | --- | --- |
| `empresa` | Cada cliente de TuFactuScan (datos vigentes) | `id` | `nif` |
| `empresa_datos_fiscales` | Historial de razón social, forma jurídica y domicilio fiscal | `id` | (`empresa_id`, `valido_desde`) |
| `usuario` | Personas que usan la app, con su rol | `id` | `email` |
| `proveedor` | Emisores de las facturas y albaranes de cada empresa | `id` | (`empresa_id`, `nif`) |
| `documento` | Factura o albarán escaneado | `id` | `uuid` (generado en el móvil) |
| `linea_documento` | Conceptos de un documento | `id` | — |
| `imagen_documento` | Páginas escaneadas o PDF (en la base de datos solo la ruta) | `id` | (`documento_id`, `pagina`) |

## Primera forma normal (1FN)

**Exige:** que cada campo tenga un único valor (atómico) y que no haya grupos repetidos.

**Se cumple:**

- Las líneas de un documento van en `linea_documento`, una fila por concepto, y no en columnas `linea1`, `linea2`… ni en una lista dentro de un campo.
- Las páginas escaneadas van en `imagen_documento`, una fila por página.
- Cada empresa tiene varias versiones de sus datos fiscales en `empresa_datos_fiscales`, una fila por versión.
- `direccion` guarda la calle y el número en un solo campo. Se considera atómico porque para el negocio es un único dato: se compara con la factura tal como está escrito y nunca se consulta por partes.
- `texto_ocr` guarda el texto bruto reconocido. Es un solo valor que se conserva para auditoría y nunca se consulta por partes.

## Segunda forma normal (2FN)

**Exige:** estar en 1FN y que cada atributo que no forma parte de la clave dependa de la clave completa, no solo de una parte.

**Se cumple:**

- Todas las tablas usan una clave primaria simple (`id`, BIGINT autoincremental), así que no puede haber dependencias parciales de la clave primaria.
- Las claves compuestas que existen son claves candidatas, declaradas como `UNIQUE`: (`documento_id`, `pagina`), (`empresa_id`, `valido_desde`) y (`empresa_id`, `nif`). En todas, los demás atributos dependen de la clave completa. Por ejemplo, la ruta de un fichero depende del documento **y** de la página, no de uno de los dos.

## Tercera forma normal (3FN)

**Exige:** estar en 2FN y que ningún atributo que no es clave dependa de otro atributo que tampoco lo es (dependencias transitivas).

**Se cumple**, con cuatro redundancias que son decisiones de diseño y no errores:

### 1. `empresa` guarda una copia de los datos fiscales vigentes

`empresa.nombre`, `forma_juridica`, `direccion`, `codigo_postal`, `municipio` y
`provincia` coinciden con la versión vigente de `empresa_datos_fiscales`.

- **Por qué se mantiene:** el login, el registro y `/api/auth/me` leen los datos vigentes sin tener que buscar cada vez qué versión está en vigor. Así el historial se añadió sin cambiar el resto del código.
- **Cómo se evita la incoherencia:** solo `EmpresaService` escribe en esos campos, y siempre copiando la versión vigente. Un cambio con fecha futura se aplica al llegar su fecha (al iniciar sesión o en `/me`).
- **Alternativa 100 % normalizada:** quitar esas columnas de `empresa` y consultar una vista `v_empresa_vigente` con la versión en vigor.

### 2. Importes que se podrían calcular

`documento.total` (base + IVA), `documento.cuota_iva` y `linea_documento.importe`
(cantidad × precio) son, en teoría, atributos derivados.

- **Por qué se guardan:** son **lo que pone el documento**, leído por el OCR y confirmado por el usuario. Una factura real puede llevar redondeos, descuentos, retención de IRPF o recargo de equivalencia, y si se calculara el total, la app podría mostrar un importe distinto del de la factura en papel.
- **Cómo se controla:** la revisión avisa si base + IVA no coincide con el total, pero no bloquea, porque es quien escanea quien comprueba el documento. Los `CHECK` impiden importes negativos.

### 3. `provincia` junto a `municipio`

Parece que la provincia depende del municipio (dependencia transitiva), pero
**por el nombre no es así**: hay municipios con el mismo nombre en provincias
distintas, así que el nombre del municipio no determina la provincia. Por eso
no es una dependencia funcional y no rompe la 3FN.

- **Cómo se evita la incoherencia:** la app rellena la provincia con la del municipio elegido de la lista oficial del INE (`municipios.csv`), y en ese caso no se puede editar.
- **Alternativa 100 % normalizada:** guardar el **código INE** del municipio y crear una tabla `municipio` (código, nombre, provincia) con los datos de `municipios.csv`. Queda como mejora futura.

### 4. `documento.empresa_id` junto a `proveedor_id`

Cuando un documento tiene proveedor, la empresa ya se podría obtener del proveedor (`proveedor.empresa_id`).

- **Por qué se mantiene:**
  - `proveedor_id` puede estar vacío (un documento sin proveedor hasta que se revisa), así que hace falta su propia empresa.
  - Todas las consultas filtran por empresa (aislamiento entre clientes, RNF03), y el índice `ix_documento_empresa_*` las hace rápidas.
- **Riesgo y control:** en teoría, un documento de una empresa podría apuntar al proveedor de otra. Lo impide el backend, que solo busca proveedores dentro de la empresa del token.
- **Mejora futura:** blindarlo también en la base de datos con una clave ajena compuesta (`proveedor_id`, `empresa_id`) → `proveedor (id, empresa_id)`.

## Otras decisiones relacionadas

- **ENUM en lugar de tablas de catálogo:** `tipo`, `estado`, `rol`, `forma_juridica` y `cargo` son listas cortas y estables que la aplicación conoce de antemano. Con `ENUM`, MySQL solo admite esos valores sin necesidad de más tablas ni JOIN. Si en el futuro hubiera que añadir valores sin cambiar el esquema, se pasarían a tablas de catálogo.
- **Borrado lógico:** `documento.eliminado` no es redundancia. Hace falta para que la sincronización avise al móvil de qué documentos se han borrado.
- **Historial que no se modifica:** las versiones de `empresa_datos_fiscales` no se editan ni se borran. Cada cambio es una fila nueva con su fecha «válido desde».
- **La copia del móvil (Room) está desnormalizada a propósito:** por ejemplo, guarda `proveedorNombre` dentro de cada documento. No es la base de datos principal, sino una caché para trabajar sin conexión. La fuente de verdad es MySQL.

## Resumen

| Forma normal | ¿Se cumple? | Observaciones |
| --- | --- | --- |
| 1FN | Sí | Líneas, páginas y versiones fiscales en tablas propias |
| 2FN | Sí | Claves primarias simples; las claves compuestas son claves candidatas |
| 3FN | Sí | Cuatro redundancias deliberadas: datos vigentes de la empresa, importes del documento, provincia y empresa del documento |

Mejoras futuras:

- Una tabla `municipio` con el código INE.
- Una clave ajena compuesta para blindar el aislamiento entre empresas.
- Una vista `v_empresa_vigente` si se quisiera eliminar la copia de los datos vigentes.
