package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.port.out.IbkrFlexQueryParser;

import java.io.InputStream;

// Stub — replace with production class when src/main/java/…/OpenCsvIbkrFlexQueryParser.java is written.
public class OpenCsvIbkrFlexQueryParser implements IbkrFlexQueryParser {

    public OpenCsvIbkrFlexQueryParser() {}

    @Override
    public IbkrSnapshot parse(InputStream csv, String filename) {
        throw new UnsupportedOperationException("not implemented");
    }
}
