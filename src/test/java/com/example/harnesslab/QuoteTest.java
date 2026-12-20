package com.example.harnesslab;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class QuoteTest {
    @Test void fee() { assertEquals(new BigDecimal("2.50"), QuoteService.fee(new BigDecimal("100"))); }
    @Test void rounding() { assertEquals(new BigDecimal("0.03"), QuoteService.fee(new BigDecimal("1"))); }
    @Test void invalid() {
        assertThrows(IllegalArgumentException.class, () -> QuoteService.fee(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> QuoteService.fee(new BigDecimal("1000001")));
    }
    @Test void intentionalFailure() { assertFalse(Boolean.getBoolean("lab.fail"), "Falha intencional do laboratório"); }
}
