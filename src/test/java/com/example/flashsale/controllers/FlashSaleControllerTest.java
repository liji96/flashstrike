package com.example.flashsale.controllers;

import com.example.flashsale.api.FlashSaleController;
import com.example.flashsale.application.FlashSaleService;
import com.example.flashsale.domain.OrderResult;
import com.example.flashsale.infrastructure.config.FlashSaleProperties;
import com.example.flashsale.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FlashSaleController.class)
@Import({
    SecurityConfig.class,
    FlashSaleControllerTest.TestConfig.class
})
class FlashSaleControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    FlashSaleService flashSaleService;

    private static final String VALID_KEY = "test-api-key";
    private static final String USER_ID = "user1";
    private static final String PRODUCT_ID = "prod1";

    @TestConfiguration
    static class TestConfig {

        @Bean
        FlashSaleProperties flashSaleProperties() {
            return new FlashSaleProperties(
                new FlashSaleProperties.Security("test-api-key"),
                new FlashSaleProperties.RateLimit(
                    3,
                    Duration.ofMinutes(2)
                ),
                new FlashSaleProperties.Inventory(
                    "IPHONE15",
                    100
                ),
                new FlashSaleProperties.Kafka(
                    "flash-sale-orders",
                    5
                )
            );
        }
    }

    @Test
    void buy_returns202_whenAccepted() throws Exception {

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.ACCEPTED);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void buy_returns410_whenSoldOut() throws Exception {

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.SOLD_OUT);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isGone())
            .andExpect(jsonPath("$.status").value("SOLD_OUT"));
    }

    @Test
    void buy_returns429_whenRateLimited() throws Exception {

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.RATE_LIMITED);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.status").value("RATE_LIMITED"));
    }

    @Test
    void buy_returns409_whenConcurrentBlock() throws Exception {

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.CONCURRENT_BLOCK);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value("CONFLICT"));
    }

    @Test
    void buy_returns503_whenCircuitOpen() throws Exception {

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.CIRCUIT_OPEN);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void buy_returns500_whenError() throws Exception {

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.ERROR);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.status").value("ERROR"));
    }

    @Test
    void buy_returns400_withBlankUserId() throws Exception {

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", "")
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY))
            .andExpect(status().isBadRequest());
    }

    @Test
    void buy_returns401_withoutApiKey() throws Exception {

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void responseBody_containsCorrelationId() throws Exception {

        String correlationId = "test-correlation-id";

        when(flashSaleService.placeOrder(USER_ID, PRODUCT_ID))
            .thenReturn(OrderResult.ACCEPTED);

        mockMvc.perform(post("/api/v1/flash-sale/buy")
                .param("userId", USER_ID)
                .param("productId", PRODUCT_ID)
                .header("X-API-Key", VALID_KEY)
                .requestAttr("correlationId", correlationId))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.correlationId").value(correlationId));
    }
}
