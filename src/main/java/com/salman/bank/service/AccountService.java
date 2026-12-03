package com.salman.bank.service;

import com.salman.bank.dto.AccountResponse;
import com.salman.bank.dto.AmountRequest;
import com.salman.bank.dto.CreateAccountRequest;
import com.salman.bank.dto.TransactionResponse;
import com.salman.bank.dto.TransferRequest;
import com.salman.bank.dto.TransferResponse;
import com.salman.bank.exception.AccountNotFoundException;
import com.salman.bank.exception.InvalidTransactionException;
import com.salman.bank.model.Account;
import com.salman.bank.model.BankTransaction;
import com.salman.bank.model.TransactionType;
import com.salman.bank.repository.AccountRepository;
import com.salman.bank.repository.TransactionRepository;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business rules for accounts and money movement. Every operation that changes a balance
 * runs in a single database transaction and writes a ledger entry, so balances and
 * history can never drift apart.
 */
@Service
public class AccountService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public AccountService(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public AccountResponse openAccount(CreateAccountRequest request) {
        Account account = new Account(generateAccountNumber(), request.ownerName().trim(),
                request.email().trim().toLowerCase(), request.type());
        accountRepository.save(account);

        BigDecimal initialDeposit = request.initialDeposit();
        if (initialDeposit != null && initialDeposit.signum() > 0) {
            BigDecimal amount = validateAmount(initialDeposit);
            account.credit(amount);
            transactionRepository.save(new BankTransaction(account, TransactionType.DEPOSIT, amount,
                    "Opening deposit", null));
        }
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts() {
        return accountRepository.findAllByOrderByCreatedAtAsc().stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String accountNumber) {
        return AccountResponse.from(findAccount(accountNumber));
    }

    @Transactional
    public TransactionResponse deposit(String accountNumber, AmountRequest request) {
        BigDecimal amount = validateAmount(request.amount());
        Account account = findAccount(accountNumber);
        account.credit(amount);
        BankTransaction tx = transactionRepository.save(new BankTransaction(account, TransactionType.DEPOSIT,
                amount, describe(request.description(), "Deposit"), null));
        return TransactionResponse.from(tx);
    }

    @Transactional
    public TransactionResponse withdraw(String accountNumber, AmountRequest request) {
        BigDecimal amount = validateAmount(request.amount());
        Account account = findAccount(accountNumber);
        account.debit(amount); // throws InsufficientFundsException before anything is written
        BankTransaction tx = transactionRepository.save(new BankTransaction(account, TransactionType.WITHDRAWAL,
                amount, describe(request.description(), "Withdrawal"), null));
        return TransactionResponse.from(tx);
    }

    /** Moves money between two accounts atomically: both sides succeed or neither does. */
    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        if (request.fromAccount().equals(request.toAccount())) {
            throw new InvalidTransactionException("Cannot transfer to the same account");
        }
        BigDecimal amount = validateAmount(request.amount());
        Account from = findAccount(request.fromAccount());
        Account to = findAccount(request.toAccount());

        from.debit(amount);
        to.credit(amount);

        String reference = UUID.randomUUID().toString();
        String note = describe(request.description(), "Transfer");
        BankTransaction out = transactionRepository.save(new BankTransaction(from, TransactionType.TRANSFER_OUT,
                amount, note + " to " + to.getAccountNumber(), reference));
        transactionRepository.save(new BankTransaction(to, TransactionType.TRANSFER_IN,
                amount, note + " from " + from.getAccountNumber(), reference));

        return new TransferResponse(reference, from.getAccountNumber(), to.getAccountNumber(), amount,
                from.getBalance(), out.getTimestamp());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactions(String accountNumber) {
        findAccount(accountNumber); // 404 for unknown accounts instead of an empty list
        return transactionRepository.findByAccountAccountNumberOrderByTimestampDescIdDesc(accountNumber).stream()
                .map(TransactionResponse::from)
                .toList();
    }

    private Account findAccount(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    /** Guards the rules even when the service is called without HTTP validation. */
    static BigDecimal validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidTransactionException("Amount can have at most 2 decimal places");
        }
        return amount.setScale(2);
    }

    private static String describe(String description, String fallback) {
        return (description == null || description.isBlank()) ? fallback : description.trim();
    }

    private String generateAccountNumber() {
        String number;
        do {
            number = "10" + String.format("%08d", RANDOM.nextInt(100_000_000));
        } while (accountRepository.existsByAccountNumber(number));
        return number;
    }
}
