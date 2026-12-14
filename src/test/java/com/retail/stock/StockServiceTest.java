package com.retail.stock;

import com.retail.common.ResourceNotFoundException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    private static Validator validator;

    @Mock
    private StockRepository stockRepository;

    private StockService stockService;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        stockService = new StockService(stockRepository);
    }

    @Test
    void initCreatesStockAtZeroQuantity() {
        InitStockRequest request = new InitStockRequest("product-1", "SKU-1", 0);
        StockEntry saved = new StockEntry("stock-1", "product-1", "SKU-1", 0, 0, null);

        when(stockRepository.existsByProductId("product-1")).thenReturn(false);
        when(stockRepository.save(any(StockEntry.class))).thenReturn(saved);

        StockResponse response = stockService.init(request);

        assertThat(response.quantity()).isZero();
        assertThat(response.availableQuantity()).isZero();
        verify(stockRepository).save(any(StockEntry.class));
    }

    @Test
    void initRejectsExistingProductStock() {
        InitStockRequest request = new InitStockRequest("product-1", "SKU-1", 5);
        when(stockRepository.existsByProductId("product-1")).thenReturn(true);

        assertThatThrownBy(() -> stockService.init(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stock already exists");
    }

    @Test
    void adjustInIncreasesQuantity() {
        StockEntry existing = new StockEntry("stock-1", "product-1", "SKU-1", 5, 1, null);
        StockEntry saved = new StockEntry("stock-1", "product-1", "SKU-1", 8, 1, null);

        when(stockRepository.findByProductId("product-1")).thenReturn(Optional.of(existing));
        when(stockRepository.save(any(StockEntry.class))).thenReturn(saved);

        StockResponse response = stockService.adjust(
                "product-1",
                new StockAdjustRequest(3, AdjustDirection.IN));

        assertThat(response.quantity()).isEqualTo(8);
        assertThat(response.availableQuantity()).isEqualTo(7);
    }

    @Test
    void adjustOutDecreasesQuantity() {
        StockEntry existing = new StockEntry("stock-1", "product-1", "SKU-1", 5, 1, null);
        StockEntry saved = new StockEntry("stock-1", "product-1", "SKU-1", 2, 1, null);

        when(stockRepository.findByProductId("product-1")).thenReturn(Optional.of(existing));
        when(stockRepository.save(any(StockEntry.class))).thenReturn(saved);

        StockResponse response = stockService.adjust(
                "product-1",
                new StockAdjustRequest(3, AdjustDirection.OUT));

        assertThat(response.quantity()).isEqualTo(2);
    }

    @Test
    void adjustOutRejectsQuantityAboveStock() {
        StockEntry existing = new StockEntry("stock-1", "product-1", "SKU-1", 2, 0, null);
        when(stockRepository.findByProductId("product-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> stockService.adjust(
                "product-1",
                new StockAdjustRequest(3, AdjustDirection.OUT)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Insufficient stock");
    }

    @Test
    void findRejectsUnknownProduct() {
        when(stockRepository.findByProductId("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stockService.findByProductId("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Stock not found with id: missing");
    }

    @Test
    void rejectsNegativeInitialQuantityAndZeroDelta() {
        assertThat(validator.validate(new InitStockRequest("product-1", "SKU-1", -1)))
                .isNotEmpty();
        assertThat(validator.validate(new StockAdjustRequest(0, AdjustDirection.OUT)))
                .isNotEmpty();
    }
}
