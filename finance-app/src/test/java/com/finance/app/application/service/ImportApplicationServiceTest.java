package com.finance.app.application.service;

import com.finance.app.domain.exception.UnrecognisedFormatException;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.*;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.domain.port.out.ImportTarget;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@SuppressWarnings({"unchecked", "rawtypes"})
class ImportApplicationServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);

    @Mock private ImportFormatPlugin plugin;
    @Mock private ImportTarget target;

    private ImportApplicationService sut;

    @BeforeEach
    void setUp() {
        given(plugin.dataType()).willReturn(ImportDataType.PORTFOLIO);
        given(plugin.formatName()).willReturn("Fake Format");
        given(target.dataType()).willReturn(ImportDataType.PORTFOLIO);
        sut = new ImportApplicationService(new ImportPluginRegistry(List.of(plugin)), List.of(target));
    }

    private static ParseResult clean() {
        var row = new ImportRow(2, new LinkedHashMap<>());
        return new ParseResult(DATE, List.of(row), List.of());
    }

    private static ParseResult withErrors() {
        return new ParseResult(DATE, List.of(),
                List.of(new ImportError(2, "Quantity", "Not a number: 'x'")));
    }

    // T.IMP1
    @Test
    void preview_unknownFormat_throwsListingSupportedFormats() {
        given(plugin.detects("junk")).willReturn(false);

        assertThatThrownBy(() -> sut.preview(ImportDataType.PORTFOLIO, "junk"))
                .isInstanceOf(UnrecognisedFormatException.class)
                .hasMessageContaining("Fake Format");
    }

    // T.IMP2
    @Test
    void preview_cleanParse_callsMapAndReturnsPayload() {
        var snapshot = new IbkrSnapshot(DATE, List.of(), List.of());
        given(plugin.detects("ok")).willReturn(true);
        given(plugin.parse("ok")).willReturn(clean());
        given(plugin.map(any())).willReturn(snapshot);

        PendingImport p = sut.preview(ImportDataType.PORTFOLIO, "ok");

        assertThat(p.domainPayload()).isSameAs(snapshot);
        assertThat(p.preview().formatName()).isEqualTo("Fake Format");
        assertThat(p.preview().asOfDate()).isEqualTo(DATE);
        assertThat(p.preview().rowCount()).isEqualTo(1);
        assertThat(p.preview().hasErrors()).isFalse();
    }

    // T.IMP3
    @Test
    void preview_parseWithErrors_doesNotCallMapAndPayloadIsNull() {
        given(plugin.detects("bad")).willReturn(true);
        given(plugin.parse("bad")).willReturn(withErrors());

        PendingImport p = sut.preview(ImportDataType.PORTFOLIO, "bad");

        verify(plugin, never()).map(any());
        assertThat(p.domainPayload()).isNull();
        assertThat(p.preview().hasErrors()).isTrue();
        assertThat(p.preview().errorRowNumbers()).containsExactly(2);
    }

    // T.IMP4
    @Test
    void confirm_cleanPending_callsTargetSave() {
        var snapshot = new IbkrSnapshot(DATE, List.of(), List.of());
        given(plugin.detects("ok")).willReturn(true);
        given(plugin.parse("ok")).willReturn(clean());
        given(plugin.map(any())).willReturn(snapshot);
        PendingImport p = sut.preview(ImportDataType.PORTFOLIO, "ok");

        sut.confirm(p);

        verify(target).save(snapshot);
    }

    // T.IMP5
    @Test
    void confirm_pendingWithErrors_throwsAndDoesNotSave() {
        given(plugin.detects("bad")).willReturn(true);
        given(plugin.parse("bad")).willReturn(withErrors());
        PendingImport p = sut.preview(ImportDataType.PORTFOLIO, "bad");

        assertThatThrownBy(() -> sut.confirm(p)).isInstanceOf(IllegalStateException.class);
        verify(target, never()).save(any());
    }
}
