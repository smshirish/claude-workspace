package com.finance.app.domain.model.importing;

import java.util.List;

public enum ImportDataType {
    PORTFOLIO("Portfolio", List.of("Symbol", "Description", "Asset Class", "Currency", "Quantity",
            "Cost Basis", "Mark Price", "Position Value", "Unrealized P&L", "Report Date")),
    TRADES("Trades", List.of("Symbol", "Date/Time", "Quantity", "Trade Price", "Proceeds", "Commission",
            "Realised P&L", "Currency", "Trade ID")),
    ACCOUNTS("Accounts", List.of("Bank Name", "Account Number", "Account Type", "Balance", "Currency",
            "As Of Date"));

    private final String label;
    private final List<String> columns;

    ImportDataType(String label, List<String> columns) {
        this.label = label;
        this.columns = columns;
    }

    public String label() { return label; }
    public List<String> columns() { return columns; }
}
