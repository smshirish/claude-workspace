package com.finance.app.domain.model;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class ImportSelection {
	private final ImportRecord selected;
	private final boolean isDefault;

	private ImportSelection(ImportRecord selected, boolean isDefault) {
		this.selected = selected;
		this.isDefault = isDefault;
	}

	private static final Comparator<ImportRecord> ORDER = (a, b) -> {
		if (a.importedAt() != null && b.importedAt() != null) {
			int c = b.importedAt().compareTo(a.importedAt());
			if (c != 0) return c;
		} else if (a.importedAt() != null) {
			return -1;
		} else if (b.importedAt() != null) {
			return 1;
		} else {
			int c = cmpDateDesc(a, b);
			if (c != 0) return c;
		}
		return b.id().compareTo(a.id());
	};

	private static int cmpDateDesc(ImportRecord a, ImportRecord b) {
		if (a.date() == null || b.date() == null) {
			return a.date() == b.date() ? 0 : (a.date() == null ? 1 : -1);
		}
		return b.date().compareTo(a.date());
	}

	public static List<ImportRecord> order(List<ImportRecord> imports) {
		return imports.stream().sorted(ORDER).toList();
	}

	public static Optional<ImportRecord> defaultOf(List<ImportRecord> imports) {
		List<ImportRecord> ordered = order(imports);
		return ordered.stream()
				.filter(r -> r.date() != null)
				.map(ImportRecord::date)
				.max(Comparator.naturalOrder())
				.flatMap(max -> ordered.stream().filter(r -> max.equals(r.date())).findFirst());
	}

	public static ImportSelection resolve(List<ImportRecord> imports, String importId, LocalDate asOfDate) {
		ImportRecord def = defaultOf(imports).orElse(null);
		ImportRecord chosen = null;
		if (importId != null && !importId.isBlank()) {
			chosen = imports.stream().filter(r -> importId.equals(r.id())).findFirst().orElse(null);
		}
		if (chosen == null && asOfDate != null) {
			chosen = order(imports).stream().filter(r -> asOfDate.equals(r.date())).findFirst().orElse(null);
		}
		if (chosen == null) chosen = def;
		return new ImportSelection(chosen, chosen != null && chosen.equals(def));
	}

	public ImportRecord selected() {
		return selected;
	}

	public boolean isDefault() {
		return isDefault;
	}
}
