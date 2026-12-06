package com.finance.app.application.service;

import com.finance.app.domain.model.importing.*;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.domain.port.out.ImportTarget;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SuppressWarnings({"unchecked", "rawtypes"})
class ImportApplicationServiceAccountsTest {

    // T.IASA1
    @Test
    void confirm_accountsPending_routedToAccountsTarget() {
        ImportDataType accounts = ImportDataType.valueOf("ACCOUNTS");
        ImportTarget accountsTarget = Mockito.mock(ImportTarget.class);
        ImportTarget portfolioTarget = Mockito.mock(ImportTarget.class);
        ImportFormatPlugin plugin = Mockito.mock(ImportFormatPlugin.class);
        given(accountsTarget.dataType()).willReturn(accounts);
        given(portfolioTarget.dataType()).willReturn(ImportDataType.PORTFOLIO);
        given(plugin.dataType()).willReturn(accounts);
        given(plugin.formatName()).willReturn("Bank accounts sheet");
        var sut = new ImportApplicationService(new ImportPluginRegistry(List.of(plugin)),
                List.of(portfolioTarget, accountsTarget));
        var payload = new AccountImport(LocalDate.of(2026, 10, 10), List.of(), true);
        var preview = new ImportPreview(accounts, "Bank accounts sheet", LocalDate.of(2026, 10, 10),
                accounts.columns(), List.of(), List.of());

        sut.confirm(new PendingImport(preview, payload));

        verify(accountsTarget).save(payload);
        verify(portfolioTarget, never()).save(Mockito.any());
    }
}
