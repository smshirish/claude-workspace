package com.finance.app.domain.model.importing;

import java.io.Serializable;
import java.time.LocalDate;

public record DateRange(LocalDate from, LocalDate to) implements Serializable {}
