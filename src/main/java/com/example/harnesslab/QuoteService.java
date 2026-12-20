package com.example.harnesslab;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class QuoteService {
    private QuoteService() {}
    public static BigDecimal fee(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("1000000")) > 0)
            throw new IllegalArgumentException("amount must be between 0 and 1000000 (exclusive lower bound)");
        return amount.multiply(new BigDecimal("0.025")).setScale(2, RoundingMode.HALF_UP);
    }
}
