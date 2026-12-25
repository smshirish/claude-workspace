package com.finance.app.testsupport;

import com.finance.app.infrastructure.adapter.out.importing.ImportDateFormats;

import java.util.List;

public final class ImportDateFormatsFixture {

    private ImportDateFormatsFixture() {}

    public static ImportDateFormats dateFormats() {
        return new ImportDateFormats(List.of("dd/MM/yyyy", "yyyy-MM-dd"),
                List.of("dd/MM/yyyy HH:mm", "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss"));
    }
}
