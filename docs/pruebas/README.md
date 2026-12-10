# Pruebas de TuFactuScan

Esta carpeta recoge las pruebas de funcionamiento de TuFactuScan, ordenadas por fases. Sirve como evidencia para la memoria del proyecto (objetivo técnico 5).

## Contenido

| Archivo | Qué contiene |
| --- | --- |
| `registro-pruebas.md` | Todas las pruebas: qué se prueba, el resultado esperado, el obtenido y la fecha |
| `capturas/` | Capturas de pantalla de cada ejecución (consola, navegador, scripts) |

## Cómo se ejecuto las pruebas cada parte

| Parte | Herramienta | Script o comando |
| --- | --- | --- |
| Base de datos | Consola de MySQL dentro de Docker | `database/03_consultas_validacion.sql` |
| Backend: arranque | Navegador | `http://localhost:8080/api/estado` |
| Backend: seguridad | PowerShell | `backend/pruebas/prueba-seguridad.ps1` |
| Backend: endpoints | PowerShell | `backend/pruebas/prueba-bloque3.ps1` |
| Backend: registro de clientes | PowerShell | `backend/pruebas/prueba-registro.ps1` |
| Backend: ficheros y sincronización | PowerShell | `backend/pruebas/prueba-bloque4.ps1` |
| App Android | Emulador o tablet, a mano | Tablas «Fase 3 · App Android» de `registro-pruebas.md` |

## Cómo se añadio cada una de las pruebas.

1. Se ejecuta la prueba y realiza una captura (`Win + Shift + S`).
2. Guardan las captura en `capturas/` con el formato `F<fase>-<bloque>-<descripción>.png`. Por ejemplo, `F2-B3-prueba-endpoints.png`.
3. Se actualiza una fila en la tabla correspondiente de `registro-pruebas.md` con el resultado obtenido, la fecha y el nombre de la captura.

## Leyenda de estados

- **Superada:** el resultado obtenido coincide con el esperado.
- **Fallida:** no coincide. Se anota la incidencia y su corrección en la sección «Incidencias».
- **Pendiente:** todavía no se ha ejecutado.
