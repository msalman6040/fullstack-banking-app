package com.salman.bank.dto;

import com.salman.bank.model.Account;
import com.salman.bank.model.AccountType;
import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        String accountNumber,
        String ownerName,
        String email,
        AccountType type,
        BigDecimal balance,
        Instant createdAt) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getAccountNumber(), account.getOwnerName(), account.getEmail(),
                account.getType(), account.getBalance(), account.getCreatedAt());
    }
}
