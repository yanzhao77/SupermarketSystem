package cn.bdqn.warehouse;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public final class WarehouseData {
    private WarehouseData() {}

    public record Warehouse(long id, String code, String name, String location) {}
    public record Product(long id, String code, String name, String unit, BigDecimal threshold) {}
    public record Stock(long warehouseId, String warehouseName, String sku, String productName,
                        String unit, BigDecimal quantity, BigDecimal threshold, boolean low) {}
    public record Movement(String warehouseName, String sku, String productName, String unit,
                           Direction direction, BigDecimal quantity, BigDecimal balanceAfter,
                           String note, String actorCode, LocalDateTime occurredAt) {}
    public enum Direction { IN, OUT }

    public record WarehouseForm(@NotBlank @Size(max=30) String code, @NotBlank @Size(max=80) String name,
                                @Size(max=150) String location) {}
    public record ProductForm(@NotBlank @Size(max=30) String code, @NotBlank @Size(max=80) String name,
                              @NotBlank @Size(max=16) String unit,
                              @NotNull @PositiveOrZero @Digits(integer=15, fraction=3) BigDecimal threshold) {}
    public record MovementForm(@NotNull @Positive Long warehouseId, @NotNull @Positive Long productId,
                               @NotNull Direction direction,
                               @NotNull @Positive @Digits(integer=15, fraction=3) BigDecimal quantity,
                               @Size(max=200) String note, @NotNull UUID requestId) {}
}
