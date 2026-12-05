package com.finance.app.domain.port.in;

import java.time.LocalDate;

public record ImportResult(int accountCount, LocalDate asOfDate) {}
