package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.FxPairConfigRepository;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class IbkrFlexQueryPlugin implements ImportFormatPlugin<IbkrSnapshot> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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

    private final FxPairConfigRepository fxPairConfigRepository;

    public IbkrFlexQueryPlugin() {
        this.fxPairConfigRepository = null;
    }

    public IbkrFlexQueryPlugin(FxPairConfigRepository fxPairConfigRepository) {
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
        List<Line> data = new ArrayList<>();
        for (Line line : CsvImportSupport.readLines(content)) {
            if (line.is("HEADER", "POST")) {
                if (header == null) header = line;
            } else if (line.is("DATA", "POST")) {
                data.add(line);
            }
        }
        return CsvImportSupport.positions(header, data, COLUMNS, DATE_FMT, "DD/MM/YYYY", new ArrayList<ImportError>(), null);
    }

    @Override
    public IbkrSnapshot map(ParseResult parsed) {
        List<IbkrPosition> positions = parsed.rows().stream().map(CsvImportSupport::toPosition).toList();
        return new IbkrSnapshot(parsed.asOfDate(), positions, List.of());
    }
}
