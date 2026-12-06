# Fase 3 · Registro de clientes

| Dato | Valor |
| --- | --- |
| Fecha de la decisión | 06/12/2026 |
| Estado | Backend implementado (paso 1). Pantalla de la app pendiente (paso 2) |
| Requisitos | RF16, CU12, RNF09 y reglas de negocio 5 a 8 (`docs/fase1/01-requisitos.md`) |

## Objetivo

Permitir que un cliente nuevo (autónomo o pyme) se dé de alta solo desde la app.
Al registrarse se crean, en una sola transacción, **su empresa** y **su primer
usuario con rol ADMIN**, que después puede dar de alta a sus empleados.

Además, el NIF que da el cliente al registrarse es el que aparecerá como
**cliente** en las facturas que recibe. La app lo usa en el OCR para distinguir
su propio NIF del NIF del proveedor (regla de negocio 6).

## Datos que se piden

| Bloque | Campo (JSON) | Obligatorio | Validación | Se guarda en |
| --- | --- | --- | --- | --- |
| Persona | `nombre` | Sí | 2–100 caracteres | `usuario.nombre` |
| | `apellidos` | Sí | 2–150 caracteres | `usuario.apellidos` |
| | `email` | Sí | Formato válido y **único** | `usuario.email` y `empresa.email` |
| | `password` | Sí | 8–100 caracteres, con letras y números | `usuario.password_hash` (BCrypt) |
| | `passwordConfirmacion` | Sí | Igual a `password` | No se guarda |
| Empresa | `razonSocial` | Sí | 2–150 caracteres | `empresa.nombre` |
| | `nombreComercial` | No | Máx. 150 caracteres | `empresa.nombre_comercial` |
| | `nif` | Sí | DNI, NIE o CIF con control válido y **único** | `empresa.nif` |
| | `direccion` | Sí | Calle y número, máx. 255 | `empresa.direccion` |
| | `codigoPostal` | Sí | 5 cifras, de 01000 a 52999 | `empresa.codigo_postal` |
| | `municipio` | Sí | Máx. 100 | `empresa.municipio` |
| | `provincia` | Sí | Máx. 100 | `empresa.provincia` |
| | `telefono` | Sí | 9 cifras empezando por 6, 7, 8 o 9; `+34` opcional, sin espacios | `empresa.telefono` |
| Consentimiento | `aceptaPrivacidad` | Sí | Debe ser `true` | `usuario.privacidad_aceptada_en` y `privacidad_version` |

### Por qué estos datos

| Dato | Motivo |
| --- | --- |
| Nombre y apellidos por separado | Ordenar por apellido y dirigirse a la persona por su nombre |
| Razón social y nombre comercial | La razón social es el nombre legal (el que sale en las facturas); el comercial es el que reconoce el usuario y se muestra en la app |
| Código postal, municipio y provincia por separado | El domicilio fiscal completo es un dato obligatorio en las facturas. Separado se puede validar y, en el futuro, filtrar por zona |
| Aceptación de la privacidad con fecha y versión | El RGPD exige poder **demostrar** el consentimiento. Guardar la versión permite volver a pedirlo si la política cambia |
| Tipo de cliente (autónomo o sociedad) | **No se pide**: se deduce del NIF (DNI/NIE = persona física, CIF = sociedad) con `ValidadorNif.esPersonaFisica` |

## Reglas de negocio

| Regla | Respuesta si no se cumple |
| --- | --- |
| Las dos contraseñas coinciden | 400 en el campo `passwordConfirmacion` |
| El NIF/DNI es válido (letra o dígito de control) | 400 en el campo `nif` |
| Una empresa por NIF | 409: «Esta empresa ya está registrada. Pide acceso a su administrador» |
| El correo no está usado por otra cuenta | 409 |
| Se acepta la política de privacidad | 400 en el campo `aceptaPrivacidad` |
| El NIF de un proveedor no puede ser el de la propia empresa | 400 al crear o editar el proveedor |
| El NIF de un proveedor, si se indica, debe ser válido | 400 al crear o editar el proveedor |

Las reglas se comprueban en el **backend**, que es quien decide. La app hará las
mismas comprobaciones de formato para avisar antes de enviar (paso 2).

## Implementación (paso 1: backend)

| Pieza | Archivo |
| --- | --- |
| Endpoint público `POST /api/auth/registro` (201 + token) | `auth/AuthController.java` |
| Lógica y reglas, en una transacción | `auth/AuthService.java` (`registrar`) |
| Datos de entrada y validaciones de formato | `auth/dto/RegistroRequest.java` |
| Validación de DNI, NIE y CIF | `comun/validacion/ValidadorNif.java` |
| Error 400 de reglas de negocio por campo | `comun/error/DatosInvalidosException.java` y `ManejadorErrores.java` |
| Ruta pública | `comun/seguridad/SeguridadConfig.java` |
| Columnas nuevas | `database/01_schema.sql` (`empresa` y `usuario`) |
| NIF de la empresa en la sesión (`empresaNif`) | `usuario/dto/UsuarioResponse.java` |
| Pruebas automáticas | `backend/pruebas/prueba-registro.ps1` |

Los NIF de los datos de prueba se han corregido para que tengan el dígito de
control válido (incidencia INC-08 del registro de pruebas).

## Pendiente

| Tema | Cuándo |
| --- | --- |
| Pantalla de registro en la app (paso 2) | Siguiente paso |
| Regla del OCR: el NIF de la empresa es el del cliente, el otro es el del proveedor | Después del paso 2 |
| **Texto de la política de privacidad y uso de datos conforme al RGPD y la LOPDGDD** | Al terminar todas las reglas de negocio y de uso de la app. Mientras tanto la versión aceptada es la «1.0» (`AuthService.VERSION_PRIVACIDAD`) |
| Verificación del correo electrónico con un enlace | Vías futuras (necesita un servidor de correo) |
| **TuFactuScan como microservicio por suscripción** (planes, pagos, alta y baja de la suscripción) | Vías futuras |
