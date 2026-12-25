package com.finance.app.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class ImportSelection {
	private final ImportRecord selected;
	private final boolean isDefault;

	private ImportSelection(ImportRecord selected, boolean isDefault) {
		this.selected = selected;
		this.isDefault = isDefault;
	}

	public static List<ImportRecord> order(List<ImportRecord> imports) {
		throw new UnsupportedOperationException("not implemented");
	}

	public static Optional<ImportRecord> defaultOf(List<ImportRecord> imports) {
		throw new UnsupportedOperationException("not implemented");
	}

	public static ImportSelection resolve(List<ImportRecord> imports, String importId, LocalDate asOfDate) {
		throw new UnsupportedOperationException("not implemented");
	}

	public ImportRecord selected() {
		throw new UnsupportedOperationException("not implemented");
	}

	public boolean isDefault() {
		throw new UnsupportedOperationException("not implemented");
	}
}
