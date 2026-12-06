package com.finance.app.domain.model.importing;

import java.io.Serializable;
import java.util.Map;

public record ImportRow(int rowNumber, Map<String, String> values) implements Serializable {}
