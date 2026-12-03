package com.salman.bank.dto;

import com.salman.bank.model.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateAccountRequest(
        @NotBlank @Size(max = 100) String ownerName,
        @NotBlank @Email String email,
        @NotNull AccountType type,
        @DecimalMin("0.00") @Digits(integer = 15, fraction = 2) BigDecimal initialDeposit) {
}
