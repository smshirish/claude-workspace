package com.finance.app.domain.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class IbkrFxRateMerge {

    private IbkrFxRateMerge() {}

    /** Per pair, an incoming rate replaces the stored one when its date is the same or later. */
    public static List<IbkrFxRate> merge(List<IbkrFxRate> stored, List<IbkrFxRate> incoming) {
        Map<String, IbkrFxRate> byPair = new LinkedHashMap<>();
        stored.forEach(r -> byPair.put(r.pair(), r));
        for (IbkrFxRate r : incoming) {
            byPair.merge(r.pair(), r, (old, next) -> next.date().isBefore(old.date()) ? old : next);
        }
        return List.copyOf(byPair.values());
    }
}
