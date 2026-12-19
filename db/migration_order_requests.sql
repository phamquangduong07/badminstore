/* ==========================================================================================
   BadStore – MIGRATION: yêu cầu huỷ / hoàn trả của khách chờ nhân viên duyệt
   Thêm 4 cột NULL vào orders. KHÔNG bảng mới, KHÔNG xoá dữ liệu. Chạy lại được.
   ========================================================================================== */
USE BadminStore;
GO
SET XACT_ABORT ON;
GO

IF COL_LENGTH('dbo.orders', 'request_type') IS NULL
    ALTER TABLE dbo.orders ADD request_type VARCHAR(20) NULL;
GO
IF COL_LENGTH('dbo.orders', 'request_reason') IS NULL
    ALTER TABLE dbo.orders ADD request_reason NVARCHAR(500) NULL;
GO
IF COL_LENGTH('dbo.orders', 'request_at') IS NULL
    ALTER TABLE dbo.orders ADD request_at DATETIME2 NULL;
GO
IF COL_LENGTH('dbo.orders', 'request_reject_reason') IS NULL
    ALTER TABLE dbo.orders ADD request_reject_reason NVARCHAR(500) NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = 'CK_orders_request_type'
               AND parent_object_id = OBJECT_ID('dbo.orders'))
    ALTER TABLE dbo.orders ADD CONSTRAINT CK_orders_request_type
        CHECK (request_type IS NULL OR request_type IN ('CANCEL','RETURN'));
GO

/* Hàng đợi yêu cầu: chỉ index các dòng CÓ yêu cầu nên rất nhỏ. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'IX_orders_request' AND object_id = OBJECT_ID('dbo.orders'))
    CREATE INDEX IX_orders_request ON dbo.orders(request_at DESC) WHERE request_type IS NOT NULL;
GO

SELECT COUNT(*) AS orders_with_request FROM dbo.orders WHERE request_type IS NOT NULL;
GO
PRINT N'Migration xong: orders đã có 4 cột yêu cầu huỷ/hoàn.';
GO