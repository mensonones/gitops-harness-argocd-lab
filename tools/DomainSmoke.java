package com.example.harnesslab;
import java.math.BigDecimal;
public class DomainSmoke {
    public static void main(String[] args) {
        if (!QuoteService.fee(new BigDecimal("100")).equals(new BigDecimal("2.50"))) throw new AssertionError("fee");
        if (!QuoteService.fee(new BigDecimal("1")).equals(new BigDecimal("0.03"))) throw new AssertionError("rounding");
        for (String value : new String[]{"0","-1","1000001"}) {
            try { QuoteService.fee(new BigDecimal(value)); throw new AssertionError("invalid: "+value); }
            catch (IllegalArgumentException expected) {}
        }
        System.out.println("PASS: 5 checks of real QuoteService domain logic.");
    }
}
