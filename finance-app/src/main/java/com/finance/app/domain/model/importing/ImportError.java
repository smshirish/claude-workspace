package com.finance.app.domain.model.importing;

import java.io.Serializable;

public record ImportError(int rowNumber, String column, String message) implements Serializable {}
