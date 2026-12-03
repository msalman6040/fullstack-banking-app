package com.salman.bank.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.salman.bank.dto.AmountRequest;
import com.salman.bank.dto.TransactionResponse;
import com.salman.bank.dto.TransferRequest;
import com.salman.bank.dto.TransferResponse;
import com.salman.bank.exception.AccountNotFoundException;
import com.salman.bank.exception.InsufficientFundsException;
import com.salman.bank.exception.InvalidTransactionException;
import com.salman.bank.model.Account;
import com.salman.bank.model.AccountType;
import com.salman.bank.model.BankTransaction;
import com.salman.bank.model.TransactionType;
import com.salman.bank.repository.AccountRepository;
import com.salman.bank.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private AccountService accountService;

    private Account checking;
    private Account savings;

    @BeforeEach
    void setUp() {
        checking = new Account("1000000001", "Jane Doe", "jane@example.com", AccountType.CHECKING);
        checking.credit(new BigDecimal("100.00"));
        savings = new Account("1000000002", "Jane Doe", "jane@example.com", AccountType.SAVINGS);
    }

    private void stubAccount(Account account) {
        when(accountRepository.findByAccountNumber(account.getAccountNumber())).thenReturn(Optional.of(account));
    }

    private void stubSave() {
        when(transactionRepository.save(any(BankTransaction.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void depositIncreasesBalanceAndRecordsTransaction() {
        stubAccount(checking);
        stubSave();

        TransactionResponse result = accountService.deposit("1000000001",
                new AmountRequest(new BigDecimal("50.25"), "Paycheck"));

        assertEquals(new BigDecimal("150.25"), checking.getBalance());
        assertEquals(TransactionType.DEPOSIT, result.type());
        assertEquals(new BigDecimal("150.25"), result.balanceAfter());
        assertEquals("Paycheck", result.description());
    }

    @Test
    void withdrawalWithInsufficientFundsIsRejectedAndNothingIsRecorded() {
        stubAccount(checking);

        assertThrows(InsufficientFundsException.class, () -> accountService.withdraw("1000000001",
                new AmountRequest(new BigDecimal("100.01"), null)));

        assertEquals(new BigDecimal("100.00"), checking.getBalance());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transferMovesMoneyAndWritesBothLedgerEntries() {
        stubAccount(checking);
        stubAccount(savings);
        stubSave();

        TransferResponse result = accountService.transfer(new TransferRequest(
                "1000000001", "1000000002", new BigDecimal("40.00"), "Savings"));

        assertEquals(new BigDecimal("60.00"), checking.getBalance());
        assertEquals(new BigDecimal("40.00"), savings.getBalance());
        assertEquals(new BigDecimal("60.00"), result.fromBalanceAfter());
        verify(transactionRepository, times(2)).save(any(BankTransaction.class));
    }

    @Test
    void transferWithInsufficientFundsChangesNeitherAccount() {
        stubAccount(checking);
        stubAccount(savings);

        assertThrows(InsufficientFundsException.class, () -> accountService.transfer(new TransferRequest(
                "1000000001", "1000000002", new BigDecimal("500.00"), null)));

        assertEquals(new BigDecimal("100.00"), checking.getBalance());
        assertEquals(new BigDecimal("0.00"), savings.getBalance());
    }

    @Test
    void transferToSameAccountIsRejected() {
        assertThrows(InvalidTransactionException.class, () -> accountService.transfer(new TransferRequest(
                "1000000001", "1000000001", new BigDecimal("10.00"), null)));
    }

    @Test
    void unknownAccountThrowsNotFound() {
        when(accountRepository.findByAccountNumber("9999999999")).thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class, () -> accountService.deposit("9999999999",
                new AmountRequest(new BigDecimal("10.00"), null)));
    }

    @Test
    void amountsMustBePositiveWithAtMostTwoDecimals() {
        assertThrows(InvalidTransactionException.class, () -> AccountService.validateAmount(BigDecimal.ZERO));
        assertThrows(InvalidTransactionException.class, () -> AccountService.validateAmount(new BigDecimal("-5")));
        assertThrows(InvalidTransactionException.class, () -> AccountService.validateAmount(new BigDecimal("1.005")));
        assertEquals(new BigDecimal("12.50"), AccountService.validateAmount(new BigDecimal("12.5")));
    }
}
