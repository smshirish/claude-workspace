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
import static org.mockito.Mockito.verify;

class TradesImportTargetTest {

    private final TradeRepository repo = mock(TradeRepository.class);
    private final TradesImportTarget sut = new TradesImportTarget(repo);

    // T.TIT1
    @Test
    void dataType_isTrades() {
        assertThat(sut.dataType()).isEqualTo(trades());
    }

    // T.TIT2
    @Test
    void save_delegatesToReplaceAllWithSameList() {
        List<IbkrTrade> list = List.of(trade("AAPL", LocalDateTime.of(2026, 1, 5, 10, 0), "1", "2", "T1"));

        sut.save(list);

        verify(repo).replaceAll(list);
    }
}
