package com.finance.app.domain.port.out;

import com.finance.app.domain.model.IbkrSnapshot;

import java.io.InputStream;

public interface IbkrFlexQueryParser {
    IbkrSnapshot parse(InputStream csv, String filename);
}
