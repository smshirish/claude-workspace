package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.HoldingSortField;
import com.finance.app.domain.model.HoldingsQuery;
import com.finance.app.domain.model.HoldingsImportRecord;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.model.ImportSelection;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.model.SortDirection;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/portfolio")
public class PortfolioController {

    private static final int STALE_AFTER_DAYS = 14;

    private static final Map<String, HoldingSortField> SORT_FIELD_MAP = Map.of(
            "symbol",         HoldingSortField.SYMBOL,
            "assetClass",     HoldingSortField.ASSET_CLASS,
            "positionValue",  HoldingSortField.POSITION_VALUE,
            "unrealisedPnl",  HoldingSortField.UNREALISED_PNL
    );

    private final GetPortfolioUseCase getPortfolioUseCase;
    private final Clock clock;

    public PortfolioController(GetPortfolioUseCase getPortfolioUseCase, Clock clock) {
        this.getPortfolioUseCase = getPortfolioUseCase;
        this.clock = clock;
    }

    @GetMapping
    public String showPortfolio(
            @RequestParam(required = false) String sortField,
            @RequestParam(required = false) String sortDir,
            @RequestParam(required = false, defaultValue = "") String symbol,
            @RequestParam(required = false, defaultValue = "") String assetClass,
            @RequestParam(required = false) String importId,
            Model model) {

        HoldingSortField field = sortField != null ? SORT_FIELD_MAP.get(sortField) : null;
        SortDirection direction = "desc".equalsIgnoreCase(sortDir) ? SortDirection.DESC : SortDirection.ASC;
        HoldingsQuery query = new HoldingsQuery(symbol, assetClass, field, direction);

        List<HoldingsImportRecord> imports = getPortfolioUseCase.getPortfolioImports();
        ImportSelection selection = ImportSelection.resolve(
                imports.stream().map(HoldingsImportRecord::toImportRecord).toList(), importId, null);
        ImportRecord selected = selection.selected();
        PortfolioView portfolio = getPortfolioUseCase.getPortfolio(selected == null ? null : selected.id());
        List<PortfolioView.HoldingRow> holdings = query.apply(portfolio.holdingRows());
        LocalDate staleBefore = LocalDate.now(clock).minusDays(STALE_AFTER_DAYS);

        model.addAttribute("portfolioView", portfolio);
        model.addAttribute("holdings", holdings);
        model.addAttribute("holdingsSubtotal", !query.isFiltered()
                ? portfolio.holdingsSubtotalChf()
                : holdings.stream()
                        .map(PortfolioView.HoldingRow::positionValueChf)
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("holdingsFiltered", query.isFiltered());
        model.addAttribute("holdingsAsOf", portfolio.holdingsAsOf().orElse(null));
        model.addAttribute("importIdParam", selected == null ? List.of() : List.of(selected.id()));  // empty list omits the link param
        model.addAttribute("holdingsStale", (selected == null || selection.isDefault())
                && portfolio.holdingsAsOf().filter(d -> d.isBefore(staleBefore)).isPresent());
        model.addAttribute("portfolioImports", imports);
        model.addAttribute("selectedImportId", selected == null ? null : selected.id());
        model.addAttribute("selectedImport", selected);
        model.addAttribute("activeSortField", field != null ? sortField : null);
        model.addAttribute("activeSortDir", direction == SortDirection.DESC ? "desc" : "asc");
        model.addAttribute("filterSymbol", symbol);
        model.addAttribute("filterAssetClass", assetClass);
        return "portfolio";
    }
}
