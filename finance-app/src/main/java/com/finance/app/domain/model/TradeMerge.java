package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TradeMerge {
    private TradeMerge() {}

    private record Key(String symbol, LocalDateTime minute, BigDecimal quantity, BigDecimal price) {
        static Key of(IbkrTrade t) {
            return new Key(t.symbol(), t.dateTime().truncatedTo(ChronoUnit.MINUTES),
                    t.quantity().stripTrailingZeros(), t.tradePrice().stripTrailingZeros());
        }
    }

    public static List<IbkrTrade> addMissing(List<IbkrTrade> stored, List<IbkrTrade> incoming) {
        Map<Key, Integer> counts = new HashMap<>();
        for (IbkrTrade t : stored) counts.merge(Key.of(t), 1, Integer::sum);
        List<IbkrTrade> result = new ArrayList<>(stored);
        for (IbkrTrade t : incoming) {
            Key k = Key.of(t);
            int c = counts.getOrDefault(k, 0);
            if (c > 0) counts.put(k, c - 1);
            else result.add(t);
        }
        return result;
    }
}
