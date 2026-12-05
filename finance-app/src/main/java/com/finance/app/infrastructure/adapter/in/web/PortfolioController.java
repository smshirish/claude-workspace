package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.CsvRowValidationException;
import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.exception.IbkrImportException;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.in.ImportIbkrSnapshotUseCase;
import com.finance.app.domain.port.in.ImportIbkrSnapshotUseCase.ImportIbkrCommand;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Controller
@RequestMapping("/portfolio")
public class PortfolioController {

    private final GetPortfolioUseCase getPortfolioUseCase;
    private final ImportIbkrSnapshotUseCase importIbkrSnapshotUseCase;

    public PortfolioController(GetPortfolioUseCase getPortfolioUseCase,
                                ImportIbkrSnapshotUseCase importIbkrSnapshotUseCase) {
        this.getPortfolioUseCase = getPortfolioUseCase;
        this.importIbkrSnapshotUseCase = importIbkrSnapshotUseCase;
    }

    @GetMapping
    public String showPortfolio(Model model) {
        model.addAttribute("portfolioView", getPortfolioUseCase.getPortfolio());
        return "portfolio";
    }

    @PostMapping("/upload")
    public String uploadIbkr(@RequestParam("file") MultipartFile file, Model model) {
        try {
            importIbkrSnapshotUseCase.importSnapshot(
                    new ImportIbkrCommand(file.getInputStream(), file.getOriginalFilename()));
            return "redirect:/portfolio";
        } catch (CsvSchemaException e) {
            model.addAttribute("schemaError", e.getSchemaError());
            return renderWithErrors(model);
        } catch (CsvRowValidationException e) {
            model.addAttribute("rowErrors", e.getRowErrors());
            return renderWithErrors(model);
        } catch (IbkrImportException e) {
            model.addAttribute("importError", e.getMessage());
            return renderWithErrors(model);
        } catch (IOException e) {
            model.addAttribute("importError", "Could not read uploaded file.");
            return renderWithErrors(model);
        }
    }

    private String renderWithErrors(Model model) {
        model.addAttribute("portfolioView", getPortfolioUseCase.getPortfolio());
        return "portfolio";
    }
}
