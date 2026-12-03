package com.salman.bank.repository;

import com.salman.bank.model.BankTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<BankTransaction, Long> {

    List<BankTransaction> findByAccountAccountNumberOrderByTimestampDescIdDesc(String accountNumber);
}
