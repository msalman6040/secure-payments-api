package com.salman.payments.dto;

import com.salman.payments.model.Role;
import java.math.BigDecimal;

public record ProfileResponse(String email, String fullName, Role role, String accountNumber, String currency,
                              BigDecimal balance) {
}
