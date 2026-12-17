/* ==========================================================================================
   BadStore – MIGRATION: danh mục chất liệu KHUNG vợt
   Cùng khuôn shaft_materials. Chạy MỘT LẦN trên CSDL đã có. An toàn khi chạy lại.
   GIỮ cột products.frame_material làm bản sao tên để trang so sánh / chi tiết đọc như cũ.
   ========================================================================================== */
USE BadminStore;
GO
SET XACT_ABORT ON;
GO

IF OBJECT_ID('dbo.frame_materials', 'U') IS NULL
CREATE TABLE dbo.frame_materials (
    id          INT IDENTITY(1,1) PRIMARY KEY,
    name        NVARCHAR(150) NOT NULL,
    description NVARCHAR(500) NULL,
    sort_order  INT           NOT NULL CONSTRAINT DF_frame_materials_sort    DEFAULT 0,
    is_deleted  BIT           NOT NULL CONSTRAINT DF_frame_materials_deleted DEFAULT 0,
    created_at  DATETIME2     NOT NULL CONSTRAINT DF_frame_materials_created DEFAULT SYSDATETIME(),
    updated_at  DATETIME2     NOT NULL CONSTRAINT DF_frame_materials_updated DEFAULT SYSDATETIME(),
    CONSTRAINT CK_frame_materials_sort CHECK (sort_order >= 0),
    CONSTRAINT CK_frame_materials_name CHECK (LEN(LTRIM(RTRIM(name))) BETWEEN 1 AND 150)
);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'UX_frame_materials_name' AND object_id = OBJECT_ID('dbo.frame_materials'))
    CREATE UNIQUE INDEX UX_frame_materials_name ON dbo.frame_materials(name) WHERE is_deleted = 0;
GO

IF COL_LENGTH('dbo.products', 'frame_material_id') IS NULL
    ALTER TABLE dbo.products ADD frame_material_id INT NULL;
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_products_frame_material')
    ALTER TABLE dbo.products
        ADD CONSTRAINT FK_products_frame_material FOREIGN KEY (frame_material_id)
            REFERENCES dbo.frame_materials(id);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'IX_products_frame_material' AND object_id = OBJECT_ID('dbo.products'))
    CREATE INDEX IX_products_frame_material ON dbo.products(frame_material_id);
GO

BEGIN TRAN;

INSERT INTO dbo.frame_materials (name, description, sort_order, is_deleted, created_at, updated_at)
SELECT DISTINCT LTRIM(RTRIM(p.frame_material)), NULL, 0, 0, SYSDATETIME(), SYSDATETIME()
FROM dbo.products p
WHERE p.frame_material IS NOT NULL
  AND LTRIM(RTRIM(p.frame_material)) <> ''
  AND NOT EXISTS (SELECT 1 FROM dbo.frame_materials s
                  WHERE s.name = LTRIM(RTRIM(p.frame_material)));

UPDATE p
SET p.frame_material_id = s.id,
    p.updated_at = SYSDATETIME()
FROM dbo.products p
JOIN dbo.frame_materials s ON s.name = LTRIM(RTRIM(p.frame_material))
WHERE p.frame_material_id IS NULL
  AND p.frame_material IS NOT NULL
  AND LTRIM(RTRIM(p.frame_material)) <> '';

COMMIT;
GO

SELECT (SELECT COUNT(*) FROM dbo.frame_materials)                              AS frame_materials,
       (SELECT COUNT(*) FROM dbo.products WHERE frame_material_id IS NOT NULL) AS products_linked,
       (SELECT COUNT(*) FROM dbo.products
        WHERE frame_material_id IS NULL AND frame_material IS NOT NULL
          AND LTRIM(RTRIM(frame_material)) <> '')                              AS products_NOT_linked;
GO
/* products_NOT_linked phải = 0 */
PRINT N'Migration xong: danh mục frame_materials đã có và đã liên kết sản phẩm.';
GO