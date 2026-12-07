# Fase 3 · Lista de municipios del registro

| Dato | Valor |
| --- | --- |
| Fecha | 07/12/2026 |
| Uso | Sugerir el municipio del domicilio fiscal mientras se escribe en el registro de clientes |
| Fichero de la app | `android/app/src/main/assets/municipios.csv` (8.132 municipios, unos 230 KB) |
| Generador | `herramientas/generar_municipios.py` |

## Qué hace

En el registro, al escribir el municipio (por ejemplo «maja»), la app sugiere los
municipios de la **lista oficial** que coinciden, sin distinguir tildes ni
mayúsculas: *Majadahonda (Madrid)*, *Majadas (Cáceres)*… Al tocar uno se rellenan
el municipio y **su provincia**. Si un municipio no apareciera, el usuario puede
escribir el municipio y la provincia a mano.

**El usuario siempre elige:** la app solo sugiere. No se asigna nada
automáticamente a partir del código postal, así no hay errores por nuestra parte.

## Fuente de los datos

| | |
| --- | --- |
| Fuente original | **Instituto Nacional de Estadística (INE)**: «Relación de municipios y sus códigos por provincias», a **1 de enero de 2026** (publicada el 04/02/2026). Fichero oficial: `https://www.ine.es/daco/daco42/codmun/26codmun.xlsx` |
| Procesado | Proyecto abierto **Code for Spain**, conjunto «Organización administrativa de España» (`https://github.com/codeforspain/ds-organizacion-administrativa`), que convierte la relación del INE en CSV. Versión usada: 0.0.13 (13/05/2026) |
| Licencia | **ODC-PDDL** (Open Data Commons Public Domain Dedication and License): dominio público, se puede usar y redistribuir libremente, también dentro de la app |
| Cita | Fuente: INE, Relación de municipios y sus códigos por provincias (1 de enero de 2026). Procesado por Code for Spain (ODC-PDDL) |

Formato del fichero de la app (UTF-8, separado por `;`):

```
codigo_ine;municipio;provincia
28080;Majadahonda;Madrid
31203;Petilla de Aragón;Navarra
```

## Por qué esta fuente y no otras

| Alternativa | Por qué se descartó |
| --- | --- |
| Relación código postal → municipio (para rellenar el municipio desde el código postal) | En España no hay una relación oficial abierta: la base de datos de códigos postales es de **Correos** y es de pago. CartoCiudad (IGN) solo permite **visualizar** los códigos postales, no descargarlos. Los conjuntos derivados completos y actualizados también son de pago |
| Conjunto de códigos postales de GitHub (procesado del Callejero del INE) | Sus datos procesados son antiguos (2023) y no indica licencia |
| Calcular la provincia con las dos primeras cifras del código postal | **No siempre es correcto.** Hay municipios cuyo código postal es de otra provincia, por ejemplo **Petilla de Aragón**: es de **Navarra** (código 31), pero su código postal es **50686** (Zaragoza). Por eso la provincia se toma del **municipio**, que siempre es correcta |
| Tablas de provincias y municipios en MySQL | Más cambios en la base de datos de los necesarios para el proyecto. La lista va dentro de la app; el municipio y la provincia se guardan como texto en `empresa` |

La lista oficial de municipios **sí es abierta**, cambia muy poco (unos pocos
municipios al año) y ocupa poco, por eso se incluye en la app y funciona sin
conexión.

## Cómo se actualiza (una vez al año)

El INE publica la relación a 1 de enero de cada año (normalmente en febrero).

1. Descargar la versión nueva del conjunto de Code for Spain:
   `git clone --depth 1 https://github.com/codeforspain/ds-organizacion-administrativa.git`
2. Desde la carpeta del proyecto, generar la lista:
   `python herramientas/generar_municipios.py ds-organizacion-administrativa/data`
3. Comprobar el resumen que se imprime (número de municipios y 52 provincias), probar el registro en la app y hacer commit de `municipios.csv`.
4. Actualizar en este documento la fecha de la relación del INE.

## Código

| Pieza | Archivo |
| --- | --- |
| Búsqueda de sugerencias (sin tildes, primero los que empiezan por el texto) | `android/app/src/main/java/com/tufactuscan/app/data/local/Municipios.kt` |
| Campo «Municipio» con sugerencias y provincia rellenada | `ui/registro/RegistroScreen.kt` y `RegistroViewModel.kt` |
| Generador de la lista | `herramientas/generar_municipios.py` |
