package com.finance.app.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ImportRecord(String id, LocalDate date, LocalDateTime importedAt) {
}
