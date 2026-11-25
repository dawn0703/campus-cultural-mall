package cn.edu.qhucraft.catalog.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.List;

public final class AdminCatalogDtos {
    private AdminCatalogDtos() {}

    public record ProductWrite(
            @NotBlank @Size(max = 120) String name,
            @NotNull Long categoryId,
            @NotNull Long formId,
            @Size(max = 2000) String description) {}

    public record ProductCreate(
            @Valid @NotNull ProductWrite product,
            @Valid @NotNull SkuWrite initialSku,
            @Size(max = 8) List<@NotBlank String> imageUrls) {}

    public record StatusUpdate(@NotBlank @Pattern(regexp = "DRAFT|ON_SALE|OFF_SALE") String status) {}

    public record SkuWrite(
            @NotBlank @Size(max = 64) String skuCode,
            @NotBlank @Size(max = 40) String variantCode,
            @NotBlank @Size(max = 120) String specLabel,
            @Size(max = 40) String color,
            @Size(max = 40) String sizeLabel,
            @Min(1) @Max(65535) Integer capacityMl,
            @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotBlank @Pattern(regexp = "ACTIVE|DISABLED") String status) {}

    public record StockAdjustment(
            @NotNull @Min(-100000) @Max(100000) Integer delta,
            @NotBlank @Size(max = 200) String reason) {}

    public record CategoryWrite(
            Long parentId,
            @NotBlank @Size(max = 50) String name,
            @NotBlank @Size(max = 40) String code) {}

    public record ImageOrder(
            @NotNull @Size(min = 1, max = 8) List<@NotNull Long> imageIds) {}
}
