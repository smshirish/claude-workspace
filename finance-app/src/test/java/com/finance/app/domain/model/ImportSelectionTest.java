package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ImportSelectionTest {

    private static final LocalDate D1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate D2 = LocalDate.of(2026, 12, 4);

    private static ImportRecord rec(String id, LocalDate date, LocalDateTime at) {
        return new ImportRecord(id, date, at);
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 12, day, hour, 0);
    }

    // T.IS1 (R13)
    @Test
    void order_knownImportedAtDescending() {
        var a = rec("a", D1, at(10, 9));
        var b = rec("b", D2, at(12, 9));
        var c = rec("c", D1, at(11, 9));

        assertThat(ImportSelection.order(List.of(a, b, c))).containsExactly(b, c, a);
    }

    // T.IS2 (R13)
    @Test
    void order_unknownAfterKnown_thenByDateDescending() {
        var known = rec("k", D1, at(10, 9));
        var legacyOld = rec("2026-12-01", D1, null);
        var legacyNew = rec("2026-12-04", D2, null);

        assertThat(ImportSelection.order(List.of(legacyOld, known, legacyNew)))
                .containsExactly(known, legacyNew, legacyOld);
    }

    // T.IS3 (R13)
    @Test
    void order_equalImportedAt_byIdDescending() {
        var a = rec("a", D1, at(10, 9));
        var b = rec("b", D1, at(10, 9));

        assertThat(ImportSelection.order(List.of(a, b))).containsExactly(b, a);
    }

    // T.IS4 (R6)
    @Test
    void defaultOf_latestDateWinsEvenWhenOlderDateImportedLater() {
        var latestDate = rec("x", D2, at(10, 9));
        var olderDateImportedLater = rec("y", D1, at(12, 9));

        assertThat(ImportSelection.defaultOf(List.of(olderDateImportedLater, latestDate)))
                .contains(latestDate);
        assertThat(ImportSelection.order(List.of(latestDate, olderDateImportedLater)).get(0))
                .isEqualTo(olderDateImportedLater);
    }

    // T.IS5 (R6)
    @Test
    void defaultOf_latestDateImportedTwice_returnsNewerImport() {
        var first = rec("first", D2, at(10, 9));
        var second = rec("second", D2, at(10, 15));

        assertThat(ImportSelection.defaultOf(List.of(first, second))).contains(second);
    }

    // T.IS6
    @Test
    void defaultOf_emptyList_isEmpty() {
        assertThat(ImportSelection.defaultOf(List.of())).isEmpty();
    }

    // T.IS7 (R4, R5)
    @Test
    void resolve_matchingId_selectsRecord_earlierIsNotDefault() {
        var older = rec("older", D2, at(10, 9));
        var newer = rec("newer", D2, at(11, 9));

        var sel = ImportSelection.resolve(List.of(newer, older), "older", null);

        assertThat(sel.selected()).isEqualTo(older);
        assertThat(sel.isDefault()).isFalse();
    }

    // T.IS8
    @Test
    void resolve_defaultRecordChosen_isDefaultTrue() {
        var older = rec("older", D2, at(10, 9));
        var newer = rec("newer", D2, at(11, 9));

        var sel = ImportSelection.resolve(List.of(newer, older), "newer", null);

        assertThat(sel.selected()).isEqualTo(newer);
        assertThat(sel.isDefault()).isTrue();
    }

    // T.IS9 (R10)
    @Test
    void resolve_nullBlankUnknownMalformedIds_fallBackToDefault() {
        var older = rec("older", D1, at(10, 9));
        var newer = rec("newer", D2, at(9, 9));
        var imports = List.of(older, newer);

        for (String id : new String[]{null, "", "  ", "nope", "../x", "../../etc", "2026-13-45"}) {
            var sel = ImportSelection.resolve(imports, id, null);
            assertThat(sel.selected()).as("id=%s", id).isEqualTo(newer);
            assertThat(sel.isDefault()).as("id=%s", id).isTrue();
        }
    }

    // T.IS10 (old ?asOfDate= links)
    @Test
    void resolve_asOfDateFallback_returnsThatDatesNewestImport() {
        var d1Old = rec("d1old", D1, at(10, 9));
        var d1New = rec("d1new", D1, at(11, 9));
        var d2 = rec("d2", D2, at(9, 9));

        var sel = ImportSelection.resolve(List.of(d1Old, d1New, d2), null, D1);

        assertThat(sel.selected()).isEqualTo(d1New);
    }

    // T.IS11
    @Test
    void resolve_unknownAsOfDate_returnsDefault() {
        var d1 = rec("d1", D1, at(10, 9));
        var d2 = rec("d2", D2, at(9, 9));

        var sel = ImportSelection.resolve(List.of(d1, d2), "bogus", LocalDate.of(1999, 1, 1));

        assertThat(sel.selected()).isEqualTo(d2);
    }

    // T.IS12
    @Test
    void resolve_idWinsOverAsOfDate() {
        var d1 = rec("d1", D1, at(10, 9));
        var d2 = rec("d2", D2, at(9, 9));

        var sel = ImportSelection.resolve(List.of(d1, d2), "d2", D1);

        assertThat(sel.selected()).isEqualTo(d2);
    }

    // T.IS13
    @Test
    void resolve_emptyList_selectedNull() {
        assertThat(ImportSelection.resolve(List.of(), "x", null).selected()).isNull();
    }

    // T.IS14 (R9)
    @Test
    void resolve_legacyBareDateId_selectable() {
        var legacy = rec("2026-12-01", D1, null);
        var known = rec("2026-12-04_20261225T143012345", D2, at(25, 14));

        var sel = ImportSelection.resolve(List.of(known, legacy), "2026-12-01", null);

        assertThat(sel.selected()).isEqualTo(legacy);
    }
}
