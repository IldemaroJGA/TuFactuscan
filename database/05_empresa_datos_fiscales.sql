-- =====================================================================
-- TuFactuScan - Migración: historial de datos fiscales de la empresa
--
-- Uso: SOLO para una base de datos creada antes de este cambio (las nuevas
-- ya traen la tabla en 01_schema.sql). Se ejecuta una vez y no borra ningún
-- dato. Desde la carpeta del proyecto, en PowerShell:
--   Get-Content database\05_empresa_datos_fiscales.sql | docker exec -i tufactuscan-mysql mysql -uroot -proot_dev_2026 tufactuscan
--
-- Crea la tabla y, para cada empresa que ya existe, su versión 1 con los
-- datos actuales, válida desde el día en que se dio de alta.
-- =====================================================================

SET NAMES utf8mb4;

CREATE TABLE empresa_datos_fiscales (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT        NOT NULL,
  nombre          VARCHAR(150)  NOT NULL,           -- razón social en esta versión
  forma_juridica  ENUM('AUTONOMO','SL','SA') NULL,  -- tipo de empresa en esta versión
  direccion       VARCHAR(255)  NULL,               -- domicilio fiscal: calle y número
  codigo_postal   CHAR(5)       NULL,
  municipio       VARCHAR(100)  NULL,
  provincia       VARCHAR(100)  NULL,
  valido_desde    DATE          NOT NULL,           -- facturas con fecha >= esta se comprueban con estos datos
  motivo          VARCHAR(255)  NOT NULL,           -- por qué se cambió ("Alta de la empresa" en la primera)
  usuario_id      BIGINT        NULL,               -- quién hizo el cambio (NULL en las versiones creadas por migración)
  creado_en       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT pk_empresa_datos_fiscales PRIMARY KEY (id),
  -- Una sola versión por empresa y día
  CONSTRAINT uq_fiscal_empresa_fecha   UNIQUE (empresa_id, valido_desde),
  CONSTRAINT fk_fiscal_empresa         FOREIGN KEY (empresa_id)
    REFERENCES empresa (id) ON DELETE CASCADE,
  CONSTRAINT fk_fiscal_usuario         FOREIGN KEY (usuario_id)
    REFERENCES usuario (id) ON DELETE SET NULL,
  CONSTRAINT ck_fiscal_cp              CHECK (codigo_postal IS NULL OR codigo_postal REGEXP '^(0[1-9]|[1-4][0-9]|5[0-2])[0-9]{3}$')
) ENGINE = InnoDB;

-- Versión 1 de cada empresa existente (usuario_id NULL: la crea la migración)
INSERT INTO empresa_datos_fiscales
  (empresa_id, nombre, forma_juridica, direccion, codigo_postal, municipio, provincia, valido_desde, motivo)
SELECT id, nombre, forma_juridica, direccion, codigo_postal, municipio, provincia, DATE(creado_en), 'Alta de la empresa'
FROM empresa;
