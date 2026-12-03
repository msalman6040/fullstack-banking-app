package com.salman.bank.dto;

import com.salman.bank.model.BankTransaction;
import com.salman.bank.model.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long id,
        String accountNumber,
        TransactionType type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String description,
        String reference,
        Instant timestamp) {

    public static TransactionResponse from(BankTransaction tx) {
        return new TransactionResponse(tx.getId(), tx.getAccount().getAccountNumber(), tx.getType(),
                tx.getAmount(), tx.getBalanceAfter(), tx.getDescription(), tx.getReference(), tx.getTimestamp());
    }
}
