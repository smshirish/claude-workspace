package com.finance.app.domain.model.importing;

import com.finance.app.domain.model.BankAccount;

import java.time.LocalDate;
import java.util.List;

public record AccountImport(LocalDate asOfDate, List<BankAccount> accounts, boolean anonymise) {}
