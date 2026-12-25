package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.port.out.TradeRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static com.finance.app.testsupport.TradeTestSupport.trade;
import static com.finance.app.testsupport.TradeTestSupport.trades;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class TradesImportTargetTest {

    private final TradeRepository repo = mock(TradeRepository.class);
    private static final java.time.Clock CLOCK = java.time.Clock.fixed(
            java.time.Instant.parse("2026-12-25T14:30:12.345678900Z"), java.time.ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);
    private final TradesImportTarget sut = new TradesImportTarget(repo, CLOCK);

    // T.TIT1
    @Test
    void dataType_isTrades() {
        assertThat(sut.dataType()).isEqualTo(trades());
    }

    // T.TIT2
    @Test
    void save_replacesAllWithEveryTradeStampedWithClockTime() {
        var a = trade("AAPL", LocalDateTime.of(2026, 1, 5, 10, 0), "1", "2", "T1");
        var b = trade("MSFT", LocalDateTime.of(2026, 1, 6, 10, 0), "1", "2", "T2");

        sut.save(List.of(a, b));

        verify(repo, times(1)).replaceAll(List.of(a.withImportedAt(NOW), b.withImportedAt(NOW)));
    }
}
