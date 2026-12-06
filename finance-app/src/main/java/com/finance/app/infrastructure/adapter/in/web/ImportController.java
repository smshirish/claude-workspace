package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.exception.UnrecognisedFormatException;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.PendingImport;
import com.finance.app.domain.port.in.ConfirmImportUseCase;
import com.finance.app.domain.port.in.PreviewImportUseCase;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/import")
public class ImportController {

    static final String PENDING = "pendingImport";

    private final PreviewImportUseCase previewUseCase;
    private final ConfirmImportUseCase confirmUseCase;

    public ImportController(PreviewImportUseCase previewUseCase, ConfirmImportUseCase confirmUseCase) {
        this.previewUseCase = previewUseCase;
        this.confirmUseCase = confirmUseCase;
    }

    @GetMapping
    public String show(Model model, HttpSession session) {
        model.addAttribute("dataTypes", ImportDataType.values());
        if (session.getAttribute(PENDING) instanceof PendingImport p) {
            model.addAttribute("preview", p.preview());
        }
        return "import";
    }

    @PostMapping("/preview")
    public String preview(@RequestParam("dataType") ImportDataType dataType,
                          @RequestParam("file") MultipartFile file,
                          Model model, HttpSession session) throws IOException {
        model.addAttribute("dataTypes", ImportDataType.values());
        session.removeAttribute(PENDING);
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        if (content.startsWith("﻿")) content = content.substring(1);
        if (content.isBlank()) {
            model.addAttribute("formatError", "The uploaded file is empty.");
            return "import";
        }
        try {
            PendingImport pending = previewUseCase.preview(dataType, content);
            session.setAttribute(PENDING, pending);
            model.addAttribute("preview", pending.preview());
        } catch (UnrecognisedFormatException e) {
            model.addAttribute("formatError", e.getMessage());
        }
        return "import";
    }

    @PostMapping("/confirm")
    public String confirm(HttpSession session, Model model) {
        if (!(session.getAttribute(PENDING) instanceof PendingImport pending) || pending.preview().hasErrors()) {
            return "redirect:/import";
        }
        try {
            confirmUseCase.confirm(pending);
        } catch (AccountImportException e) {
            model.addAttribute("dataTypes", ImportDataType.values());
            model.addAttribute("preview", pending.preview());
            model.addAttribute("confirmError", e.getMessage());
            return "import";
        }
        session.removeAttribute(PENDING);
        if (pending.preview().dataType() == ImportDataType.ACCOUNTS) {
            return "redirect:/accounts?asOfDate=" + pending.preview().asOfDate()
                    + "&importSuccess=true&importCount=" + pending.preview().rowCount();
        }
        return "redirect:/portfolio";
    }
}
