package com.finance.app.domain.service;

import com.finance.app.domain.exception.AccountImportException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountNumberAnonymiserTest {

    private final AccountNumberAnonymiser sut = new AccountNumberAnonymiser();

    // T.AN1
    @Test
    void emptyMapping_assignsSequentialIdsInFileOrder() {
        var r = sut.assign(Map.of(), List.of("A", "B", "C"));

        assertThat(r.realToAnon()).containsEntry("A", "ANON-0001").containsEntry("B", "ANON-0002")
                .containsEntry("C", "ANON-0003");
        assertThat(r.anonToReal()).hasSize(3).containsEntry("ANON-0001", "A");
        assertThat(r.changed()).isTrue();
    }

    // T.AN2
    @Test
    void existingMapping_keepsKnownIdsAndUsesMaxPlusOne() {
        var existing = new LinkedHashMap<String, String>();
        existing.put("ANON-0001", "A");
        existing.put("ANON-0007", "B");

        var r = sut.assign(existing, List.of("B", "C"));

        assertThat(r.realToAnon()).containsEntry("B", "ANON-0007").containsEntry("C", "ANON-0008");
        assertThat(r.anonToReal()).containsEntry("ANON-0001", "A").containsEntry("ANON-0007", "B")
                .containsEntry("ANON-0008", "C").hasSize(3);
        assertThat(r.changed()).isTrue();
    }

    // T.AN3
    @Test
    void duplicateNumberInInput_sharesOneId() {
        var r = sut.assign(Map.of(), List.of("A", "A"));

        assertThat(r.anonToReal()).hasSize(1);
        assertThat(r.realToAnon()).containsEntry("A", "ANON-0001");
    }

    // T.AN4
    @Test
    void allKnown_unchangedMapAndChangedFalse() {
        var existing = Map.of("ANON-0001", "A", "ANON-0002", "B");

        var r = sut.assign(existing, List.of("B", "A"));

        assertThat(r.anonToReal()).isEqualTo(existing);
        assertThat(r.changed()).isFalse();
    }

    // T.AN5
    @Test
    void invalidExistingKey_throwsNamingKey() {
        assertThatThrownBy(() -> sut.assign(Map.of("FOO-1", "A"), List.of("A")))
                .isInstanceOf(AccountImportException.class).hasMessageContaining("FOO-1");
        assertThatThrownBy(() -> sut.assign(Map.of("ANON-x", "A"), List.of("A")))
                .isInstanceOf(AccountImportException.class).hasMessageContaining("ANON-x");
    }
}
