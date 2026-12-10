# Documentación de TuFactuScan

Documentación técnica del proyecto, organizada por fases. Cada fase tiene un
objetivo y se valida antes de pasar a la siguiente.

| Carpeta | Contenido | Archivos principales |
| --- | --- | --- |
| [`fase1/`](fase1/) | **Análisis y diseño:** requisitos, casos de uso, reglas de negocio, diseño de la API REST, modelo entidad-relación y normalización | `01-requisitos.md`, `02-api-rest.md`, `03-normalizacion.md`, `modelo-er.png` |
| [`fase2/`](fase2/) | **Backend:** copias históricas del README del backend al terminar cada bloque (el vigente es [`backend/README.md`](../backend/README.md)) | `README Fase 2 Bloque 1.md`, `README Fase 2 Bloque 2.md` |
| [`fase3/`](fase3/) | **App Android y mejoras del backend:** decisiones de diseño de la fase 3 | `registro-clientes.md`, `modo-sin-conexion.md`, `administracion.md`, `municipios.md` |
| [`memoria/`](memoria/) | **Memoria escrita** del proyecto en la plantilla oficial de ILERNA | `TuFactuScan_Memoria_ILERNA.docx` |
| [`pruebas/`](pruebas/) | **Pruebas y evidencias** de todas las fases: qué se prueba, resultado esperado y obtenido, incidencias y capturas | `registro-pruebas.md` (también en Word y PDF), `capturas/` |

## Fases del proyecto

| Fase | Objetivo | Estado |
| --- | --- | --- |
| 1 | Análisis y diseño: requisitos, base de datos MySQL y diseño de la API | Validada |
| 2 | Backend en Java con Spring Boot: seguridad JWT, endpoints REST, ficheros, sincronización, Swagger y Docker | Validada (bloques 1 a 4) |
| 3 | App Android (Kotlin y Jetpack Compose), registro de clientes, seguridad frente a abusos y administración de la empresa | Validada |

Resultado final: **208 de 208 pruebas superadas** (ver [`pruebas/registro-pruebas.md`](pruebas/registro-pruebas.md)).

## Otras carpetas del proyecto

| Carpeta | Contenido |
| --- | --- |
| `database/` | Scripts SQL: esquema, datos de prueba, consultas de validación y migraciones `04` y `05` |
| `backend/` | API REST (Java 21, Spring Boot) y sus scripts de prueba en `backend/pruebas/` |
| `android/` | App Android (Kotlin, Jetpack Compose) |
