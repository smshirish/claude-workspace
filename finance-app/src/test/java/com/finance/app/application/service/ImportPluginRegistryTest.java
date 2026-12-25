package com.finance.app.application.service;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.infrastructure.adapter.out.importing.IbkrActivityStatementPlugin;
import com.finance.app.infrastructure.adapter.out.importing.IbkrFlexQueryPlugin;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.finance.app.testsupport.ImportDateFormatsFixture.dateFormats;
import static org.assertj.core.api.Assertions.assertThat;

class ImportPluginRegistryTest {

    private final ImportPluginRegistry sut =
            new ImportPluginRegistry(List.of(new IbkrFlexQueryPlugin(dateFormats()), new IbkrActivityStatementPlugin()));

    // T.REG1
    @Test
    void detect_flexContent_returnsFlexPlugin() {
        var p = sut.detect(ImportDataType.PORTFOLIO, "HEADER,POST,Symbol\n");

        assertThat(p).isPresent();
        assertThat(p.get().formatName()).isEqualTo("IBKR Flex Query");
    }

    // T.REG2
    @Test
    void detect_activityContent_returnsActivityPlugin() {
        var p = sut.detect(ImportDataType.PORTFOLIO, "\"Open Positions\",\"Header\",\"Symbol\"\n");

        assertThat(p).isPresent();
        assertThat(p.get().formatName()).isEqualTo("IBKR Activity Statement");
    }

    // T.REG3
    @Test
    void detect_unknownContent_returnsEmpty() {
        assertThat(sut.detect(ImportDataType.PORTFOLIO, "\"Trades\",\"Header\",\"Symbol\"\n")).isEmpty();
    }

    // T.REG4
    @Test
    void formatNames_portfolio_bothInRegistrationOrder() {
        assertThat(sut.formatNames(ImportDataType.PORTFOLIO))
                .containsExactly("IBKR Flex Query", "IBKR Activity Statement");
    }
}
