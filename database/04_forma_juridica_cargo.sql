-- =====================================================================
-- TuFactuScan - Migración: tipo de empresa y cargo del responsable
--
-- Uso: SOLO para una base de datos creada antes de este cambio (las nuevas
-- ya los traen en 01_schema.sql). Se ejecuta una vez y no borra ningún dato.
-- Desde la carpeta del proyecto, en PowerShell:
--   Get-Content database\04_forma_juridica_cargo.sql | docker exec -i tufactuscan-mysql mysql -uroot -proot_dev_2026 tufactuscan
--
-- Las dos columnas son opcionales (NULL) porque las empresas y usuarios que
-- ya existen no tienen este dato. En el registro de clientes son obligatorias
-- (lo comprueba el backend).
-- =====================================================================

-- Tipo de empresa: decide qué identificador es válido (DNI/NIE, CIF con B o con A)
ALTER TABLE empresa
  ADD COLUMN forma_juridica ENUM('AUTONOMO','SL','SA') NULL AFTER nombre_comercial;

-- Cargo del responsable en la empresa (informativo; los permisos los da "rol")
ALTER TABLE usuario
  ADD COLUMN cargo ENUM('TITULAR','APODERADO_REPRESENTANTE','ADMINISTRADOR_UNICO','SOCIO','SOCIO_UNICO',
                        'APODERADO','ADMINISTRADOR','PRESIDENTE','GERENTE','GESTORIA_EXTERNA') NULL AFTER apellidos;
