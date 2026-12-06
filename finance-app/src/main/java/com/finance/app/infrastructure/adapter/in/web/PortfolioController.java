package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.port.in.GetPortfolioUseCase;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/portfolio")
public class PortfolioController {

    private final GetPortfolioUseCase getPortfolioUseCase;

    public PortfolioController(GetPortfolioUseCase getPortfolioUseCase) {
        this.getPortfolioUseCase = getPortfolioUseCase;
    }

    @GetMapping
    public String showPortfolio(Model model) {
        model.addAttribute("portfolioView", getPortfolioUseCase.getPortfolio());
        return "portfolio";
    }
}
