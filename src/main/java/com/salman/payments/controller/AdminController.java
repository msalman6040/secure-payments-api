package com.salman.payments.controller;

import com.salman.payments.dto.ReconciliationReport;
import com.salman.payments.service.ReconciliationService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ADMIN role only (enforced in SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

    private final ReconciliationService reconciliationService;

    public AdminController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/reconciliation")
    public ReconciliationReport reconciliation() {
        return reconciliationService.reconcile();
    }
}
