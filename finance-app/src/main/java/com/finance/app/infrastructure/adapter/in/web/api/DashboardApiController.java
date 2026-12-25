package com.finance.app.infrastructure.adapter.in.web.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DashboardApiController {

    @GetMapping("/dashboard")
    public Map<String, String> dashboard(Principal principal) {
        return Map.of("username", principal.getName());
    }
}
