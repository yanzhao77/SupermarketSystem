package cn.bdqn.sys.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public final class Forms {
    private Forms() {}

    public record UserForm(
        @NotBlank @Pattern(regexp = "[a-z0-9][a-z0-9_.-]{0,14}", message = "使用 1–15 位小写字母、数字、点、下划线或连字符") String userCode,
        @NotBlank @Size(max = 15) String userName,
        @NotNull @Min(1) @Max(2) Integer gender,
        @PastOrPresent @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate birthday,
        @Size(max = 15) String phone,
        @Size(max = 30) String address,
        @NotNull @Positive Long userRole) {}

    public record ProviderForm(@NotBlank @Size(max = 20) String proCode,
        @NotBlank @Size(max = 20) String proName, @Size(max = 50) String proDesc,
        @Size(max = 20) String proContact, @Size(max = 20) String proPhone,
        @Size(max = 50) String proAddress, @Size(max = 20) String proFax) {}

    public record BillForm(@NotBlank @Size(max = 20) String billCode,
        @NotBlank @Size(max = 20) String productName, @Size(max = 50) String productDesc,
        @NotBlank @Size(max = 10) String productUnit,
        @NotNull @Positive @Digits(integer = 18, fraction = 2) BigDecimal productCount,
        @NotNull @PositiveOrZero @Digits(integer = 18, fraction = 2) BigDecimal totalPrice,
        @NotNull @Min(1) @Max(2) Integer isPayment, @NotNull @Positive Long providerId) {}

    public record PasswordForm(@NotBlank @Size(max = 128) String currentPassword,
        @NotBlank @Size(min = 12, max = 72) String newPassword,
        @NotBlank @Size(max = 72) String confirmPassword) {
        @Override public String toString() { return "PasswordForm[redacted]"; }
    }

    public record ResetForm(@NotBlank @Size(min = 12, max = 72) String newPassword) {
        @Override public String toString() { return "ResetForm[redacted]"; }
    }
}
