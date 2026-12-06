package com.finance.app.domain.model.importing;

import java.io.Serializable;

public record PendingImport(ImportPreview preview, Object domainPayload) implements Serializable {}
