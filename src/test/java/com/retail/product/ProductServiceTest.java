package com.retail.product;

import com.retail.common.ResourceNotFoundException;
import com.retail.config.KafkaTopics;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    private static Validator validator;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    private ProductService productService;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, kafkaTemplate);
    }

    @Test
    void createSavesNewProduct() {
        CreateProductRequest request =
                new CreateProductRequest("Laptop", "LAP-1", "Electronics",
                        BigDecimal.valueOf(999), "Portable");
        Product saved = new Product(
                "product-1", "Laptop", "LAP-1", "Electronics",
                BigDecimal.valueOf(999), "Portable", true, null, null);

        when(productRepository.existsBySku("LAP-1")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenReturn(saved);

        ProductResponse response = productService.create(request);

        assertThat(response.id()).isEqualTo("product-1");
        assertThat(response.sku()).isEqualTo("LAP-1");
        verify(productRepository).save(any(Product.class));
        verify(kafkaTemplate).send(
                eq(KafkaTopics.PRODUCT_CREATED),
                eq("product-1"),
                argThat(event -> event instanceof ProductEvent
                        && "LAP-1".equals(((ProductEvent) event).sku())));
    }

    @Test
    void createRejectsDuplicateSku() {
        CreateProductRequest request =
                new CreateProductRequest("Laptop", "LAP-1", "Electronics",
                        BigDecimal.valueOf(999), "Portable");
        when(productRepository.existsBySku("LAP-1")).thenReturn(true);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("SKU already exists: LAP-1");
    }

    @Test
    void findByIdRejectsUnknownProduct() {
        when(productRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found with id: missing");
    }

    @Test
    void updatePreservesExistingSkuAndId() {
        Product existing = new Product(
                "product-1", "Old name", "LAP-1", "Old",
                BigDecimal.valueOf(800), null, true, null, null);
        Product saved = new Product(
                "product-1", "New name", "LAP-1", "Electronics",
                BigDecimal.valueOf(999), "Updated", false, null, null);

        when(productRepository.findById("product-1")).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenReturn(saved);

        ProductResponse response = productService.update(
                "product-1",
                new UpdateProductRequest(
                        "New name", "Electronics", BigDecimal.valueOf(999),
                        "Updated", false));

        assertThat(response.id()).isEqualTo("product-1");
        assertThat(response.sku()).isEqualTo("LAP-1");
        assertThat(response.active()).isFalse();
        verify(kafkaTemplate).send(
                eq(KafkaTopics.PRODUCT_UPDATED),
                eq("product-1"),
                argThat(event -> event instanceof ProductEvent
                        && "New name".equals(((ProductEvent) event).name())));
    }

    @Test
    void deleteRejectsUnknownProduct() {
        when(productRepository.existsById("missing")).thenReturn(false);

        assertThatThrownBy(() -> productService.delete("missing"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found with id: missing");
    }

    @Test
    void rejectsBlankNameAndNonPositivePrice() {
        CreateProductRequest request =
                new CreateProductRequest(" ", " ", " ", BigDecimal.ZERO, null);

        assertThat(validator.validate(request)).isNotEmpty();
    }
}
