package com.salman.bank.config;

import com.salman.bank.dto.AccountResponse;
import com.salman.bank.dto.AmountRequest;
import com.salman.bank.dto.CreateAccountRequest;
import com.salman.bank.dto.TransferRequest;
import com.salman.bank.model.AccountType;
import com.salman.bank.repository.AccountRepository;
import com.salman.bank.service.AccountService;
import java.math.BigDecimal;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Creates two sample accounts with some history so the dashboard has data on first run. */
@Component
@ConditionalOnProperty(name = "bank.demo-data", havingValue = "true")
public class DemoDataLoader implements CommandLineRunner {

    private final AccountService accountService;
    private final AccountRepository accountRepository;

    public DemoDataLoader(AccountService accountService, AccountRepository accountRepository) {
        this.accountService = accountService;
        this.accountRepository = accountRepository;
    }

    @Override
    public void run(String... args) {
        if (accountRepository.count() > 0) {
            return;
        }
        AccountResponse checking = accountService.openAccount(new CreateAccountRequest(
                "Jane Doe", "jane.doe@example.com", AccountType.CHECKING, new BigDecimal("2500.00")));
        AccountResponse savings = accountService.openAccount(new CreateAccountRequest(
                "Jane Doe", "jane.doe@example.com", AccountType.SAVINGS, new BigDecimal("10000.00")));

        accountService.deposit(checking.accountNumber(), new AmountRequest(new BigDecimal("1850.00"), "Payroll"));
        accountService.withdraw(checking.accountNumber(), new AmountRequest(new BigDecimal("120.45"), "Groceries"));
        accountService.transfer(new TransferRequest(checking.accountNumber(), savings.accountNumber(),
                new BigDecimal("500.00"), "Monthly savings"));
    }
}
