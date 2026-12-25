package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.exception.InvalidFxPairConfigException;
import com.finance.app.domain.model.CurrencyPair;
import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.FxPairConfigRepository;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class IbkrFlexQueryPlugin implements ImportFormatPlugin<IbkrSnapshot> {

    private static final Map<String, String> COLUMNS = new LinkedHashMap<>();
    static {
        COLUMNS.put("Symbol", "Symbol");
        COLUMNS.put("Description", "Description");
        COLUMNS.put("Asset Class", "AssetClass");
        COLUMNS.put("Currency", "CurrencyPrimary");
        COLUMNS.put("Quantity", "Quantity");
        COLUMNS.put("Cost Basis", "CostBasisMoney");
        COLUMNS.put("Mark Price", "MarkPrice");
        COLUMNS.put("Position Value", "PositionValue");
        COLUMNS.put("Unrealized P&L", "FifoPnlUnrealized");
        COLUMNS.put("Report Date", "ReportDate");
    }

    private final ImportDateFormats dateFormats;
    private final FxPairConfigRepository fxPairConfigRepository;

    public IbkrFlexQueryPlugin(ImportDateFormats dateFormats) {
        this(dateFormats, null);
    }

    public IbkrFlexQueryPlugin(ImportDateFormats dateFormats, FxPairConfigRepository fxPairConfigRepository) {
        this.dateFormats = dateFormats;
        this.fxPairConfigRepository = fxPairConfigRepository;
    }

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override public String formatName() { return "IBKR Flex Query"; }

    @Override
    public boolean detects(String content) {
        Line first = CsvImportSupport.firstNonBlank(CsvImportSupport.readLines(content));
        return first != null && first.is("HEADER", "POST");
    }

    @Override
    public ParseResult parse(String content) {
        Line header = null;
        Line rateHeader = null;
        List<Line> data = new ArrayList<>();
        List<Line> rateData = new ArrayList<>();
        for (Line line : CsvImportSupport.readLines(content)) {
            if (line.is("HEADER", "POST")) {
                if (header == null) header = line;
            } else if (line.is("DATA", "POST")) {
                data.add(line);
            } else if (line.is("HEADER", "RATE")) {
                if (rateHeader == null) rateHeader = line;
            } else if (line.is("DATA", "RATE")) {
                rateData.add(line);
            }
        }
        List<ImportError> errors = new ArrayList<>();
        List<IbkrFxRate> rates = IbkrRateSection.parse(rateHeader, rateData, configuredPairs(errors),
                dateFormats, errors);
        return CsvImportSupport.positions(header, data, COLUMNS,
                dateFormats::parseDate, dateFormats.dateHint(), errors, rates);
    }

    private List<CurrencyPair> configuredPairs(List<ImportError> errors) {
        if (fxPairConfigRepository == null) return List.of();
        try {
            return fxPairConfigRepository.load();
        } catch (InvalidFxPairConfigException e) {
            errors.add(new ImportError(0, "FxRates.yaml", e.getMessage()));
            return List.of();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public IbkrSnapshot map(ParseResult parsed) {
        List<IbkrPosition> positions = parsed.rows().stream().map(CsvImportSupport::toPosition).toList();
        return new IbkrSnapshot(parsed.asOfDate(), positions, List.of(), (List<IbkrFxRate>) parsed.extra());
    }
}
