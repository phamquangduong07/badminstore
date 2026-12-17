/* ==========================================================================================
   BadStore – MIGRATION: vai trò STAFF + danh mục chất liệu thân vợt
   ------------------------------------------------------------------------------------------
   Chạy MỘT LẦN trên CSDL ĐÃ CÓ (BadminStore). An toàn khi chạy lại nhiều lần.
   KHÔNG xoá dữ liệu. KHÔNG đổi cột shaft_material hiện có.

   Gồm 2 việc, gộp một lần để cả nhóm chỉ phải chạy SQL một lượt:
     1. Mở CK_users_role cho phép 'STAFF'  → nền cho chức năng quản lý nhân viên
     2. Tạo shaft_materials + products.shaft_material_id, tự sinh danh mục từ
        các giá trị shaft_material đang có rồi liên kết → không sản phẩm nào mất thông số

   Vì sao GIỮ cột shaft_material: trang so sánh / chi tiết / giỏ đang đọc cột chữ này.
   Giữ nó làm bản sao của tên danh mục để mọi nơi đang đọc không phải sửa.
   Cột shaft_material_id mới là nguồn sự thật khi admin chọn từ ô chọn.

   CÁCH CHẠY:
     sqlcmd -S localhost,1433 -U sa -P <matkhau> -C -I -f 65001 -d BadminStore -i db\migration_staff_shaft_material.sql
   Hoặc mở file trong SSMS rồi F5.
   ========================================================================================== */
USE BadminStore;
GO
SET XACT_ABORT ON;
GO

/* ===================== 1. VAI TRÒ STAFF ===================== */
/* VARCHAR(20) chứa được 'STAFF' nên chỉ cần nới CHECK, không đổi kiểu cột. */
IF EXISTS (SELECT 1 FROM sys.check_constraints
           WHERE name = 'CK_users_role' AND parent_object_id = OBJECT_ID('dbo.users'))
    ALTER TABLE dbo.users DROP CONSTRAINT CK_users_role;
GO
ALTER TABLE dbo.users
    ADD CONSTRAINT CK_users_role CHECK (role IN ('ADMIN','STAFF','CUSTOMER'));
GO

/* ===================== 2. DANH MỤC CHẤT LIỆU THÂN VỢT ===================== */
/* Cùng khuôn weight_classes / brands: danh mục + xoá mềm + thứ tự hiển thị.
   UNIQUE có lọc is_deleted = 0 (theo khuôn brands) để tên đã xoá mềm dùng lại được. */
IF OBJECT_ID('dbo.shaft_materials', 'U') IS NULL
CREATE TABLE dbo.shaft_materials (
    id          INT IDENTITY(1,1) PRIMARY KEY,
    name        NVARCHAR(150) NOT NULL,
    description NVARCHAR(500) NULL,
    sort_order  INT           NOT NULL CONSTRAINT DF_shaft_materials_sort    DEFAULT 0,
    is_deleted  BIT           NOT NULL CONSTRAINT DF_shaft_materials_deleted DEFAULT 0,
    created_at  DATETIME2     NOT NULL CONSTRAINT DF_shaft_materials_created DEFAULT SYSDATETIME(),
    updated_at  DATETIME2     NOT NULL CONSTRAINT DF_shaft_materials_updated DEFAULT SYSDATETIME(),
    CONSTRAINT CK_shaft_materials_sort CHECK (sort_order >= 0),
    CONSTRAINT CK_shaft_materials_name CHECK (LEN(LTRIM(RTRIM(name))) BETWEEN 1 AND 150)
);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'UX_shaft_materials_name' AND object_id = OBJECT_ID('dbo.shaft_materials'))
    CREATE UNIQUE INDEX UX_shaft_materials_name ON dbo.shaft_materials(name) WHERE is_deleted = 0;
GO

/* Khoá ngoại từ products: thêm cột trước, khoá ngoại sau (products đã tồn tại từ trước). */
IF COL_LENGTH('dbo.products', 'shaft_material_id') IS NULL
    ALTER TABLE dbo.products ADD shaft_material_id INT NULL;
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_products_shaft_material')
    ALTER TABLE dbo.products
        ADD CONSTRAINT FK_products_shaft_material FOREIGN KEY (shaft_material_id)
            REFERENCES dbo.shaft_materials(id);
GO
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'IX_products_shaft_material' AND object_id = OBJECT_ID('dbo.products'))
    CREATE INDEX IX_products_shaft_material ON dbo.products(shaft_material_id);
GO

/* ===================== 3. SINH DANH MỤC TỪ DỮ LIỆU CŨ + LIÊN KẾT ===================== */
/* Một dòng cho mỗi giá trị chữ khác nhau đang có. Collation Vietnamese_100_CI_AS nên
   'Namd' và 'namd' gom về một dòng — đúng cách brands đang chống trùng.
   Lấy cả sản phẩm đã xoá mềm để không mẫu nào mất thông số khi mở lại. */
BEGIN TRAN;

INSERT INTO dbo.shaft_materials (name, description, sort_order, is_deleted, created_at, updated_at)
SELECT DISTINCT LTRIM(RTRIM(p.shaft_material)), NULL, 0, 0, SYSDATETIME(), SYSDATETIME()
FROM dbo.products p
WHERE p.shaft_material IS NOT NULL
  AND LTRIM(RTRIM(p.shaft_material)) <> ''
  AND NOT EXISTS (SELECT 1 FROM dbo.shaft_materials s
                  WHERE s.name = LTRIM(RTRIM(p.shaft_material)));

UPDATE p
SET p.shaft_material_id = s.id,
    p.updated_at = SYSDATETIME()
FROM dbo.products p
JOIN dbo.shaft_materials s ON s.name = LTRIM(RTRIM(p.shaft_material))
WHERE p.shaft_material_id IS NULL
  AND p.shaft_material IS NOT NULL
  AND LTRIM(RTRIM(p.shaft_material)) <> '';

COMMIT;
GO

/* ===================== 4. KIỂM TRA ===================== */
SELECT (SELECT COUNT(*) FROM dbo.shaft_materials)                                   AS shaft_materials,
       (SELECT COUNT(*) FROM dbo.products WHERE shaft_material_id IS NOT NULL)      AS products_linked,
       (SELECT COUNT(*) FROM dbo.products
        WHERE shaft_material_id IS NULL AND shaft_material IS NOT NULL
          AND LTRIM(RTRIM(shaft_material)) <> '')                                   AS products_NOT_linked;
GO
/* products_NOT_linked phải = 0. Nếu khác 0, gửi kết quả này cho tôi trước khi đi tiếp. */
SELECT name, sort_order, is_deleted FROM dbo.shaft_materials ORDER BY sort_order, name;
GO
PRINT N'Migration xong: role đã cho phép STAFF, danh mục shaft_materials đã có và đã liên kết sản phẩm.';
GO