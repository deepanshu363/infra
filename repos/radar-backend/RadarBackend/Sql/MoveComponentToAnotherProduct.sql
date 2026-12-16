USE [Radar]
GO

SET ANSI_NULLS ON
GO

SET QUOTED_IDENTIFIER ON
GO

CREATE OR ALTER PROCEDURE [dbo].[MoveComponentToAnotherProduct]
    @TARGET_PRODUCT_SHORT_NAME NVARCHAR(MAX),
    @SOURCE_COMPONENT_CONFIG_SHORT_NAME NVARCHAR(MAX)
AS
BEGIN
    DECLARE @TARGET_PRODUCT_ID INT
    DECLARE @SOURCE_COMPONENT_CONFIG_ID INT

    -- Perform lookup for @SOURCE_COMPONENT_CONFIG_SHORT_NAME
    SELECT @SOURCE_COMPONENT_CONFIG_ID = ComponentConfig.Id
    FROM ComponentConfig
    WHERE ComponentConfig.ShortName = @SOURCE_COMPONENT_CONFIG_SHORT_NAME

    IF @SOURCE_COMPONENT_CONFIG_ID IS NULL
    BEGIN
        PRINT 'Could not find source component by short name.'
        RETURN;
    END

    -- Perform lookup for @TARGET_PRODUCT_SHORT_NAME
    SELECT @TARGET_PRODUCT_ID = Products.ProductId
    FROM Products
    WHERE Products.ProductShortName = @TARGET_PRODUCT_SHORT_NAME

    IF @TARGET_PRODUCT_ID IS NULL
    BEGIN
        PRINT 'Could not find product by short name.'
        RETURN;
    END

    -- Move the component config to the new product
    UPDATE ComponentConfig
    SET ProductId = @TARGET_PRODUCT_ID
    WHERE Id = @SOURCE_COMPONENT_CONFIG_ID

    UPDATE Components
    SET ProductId = @TARGET_PRODUCT_ID
    WHERE ComponentConfigId = @SOURCE_COMPONENT_CONFIG_ID

    UPDATE BuildRecords
    SET ProductId = @TARGET_PRODUCT_ID
    WHERE ComponentId IN (
        SELECT ComponentId
        FROM Components
        WHERE ComponentConfigId = @SOURCE_COMPONENT_CONFIG_ID
    )
END
GO


