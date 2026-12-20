package com.example.harnesslab;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
public class LabApplication {
    @Value("${APP_VERSION:v1}") String version;
    @Value("${FEATURE_RECEIPT:false}") boolean receipt;
    public static void main(String[] args) { SpringApplication.run(LabApplication.class, args); }
    @GetMapping("/api/quote")
    public Map<String,Object> quote(@RequestParam("amount") BigDecimal amount) {
        try { return Map.of("amount", amount, "fee", QuoteService.fee(amount), "receiptEnabled", receipt); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
    }
    @GetMapping("/api/version")
    public Map<String,String> version() { return Map.of("version", version); }
}
