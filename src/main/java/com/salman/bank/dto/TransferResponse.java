package com.salman.bank.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(
        String reference,
        String fromAccount,
        String toAccount,
        BigDecimal amount,
        BigDecimal fromBalanceAfter,
        Instant timestamp) {
}
