package org.example.iotms.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock ProductRepository repository;
    @InjectMocks ProductService service;

    @Test
    void create_savesNewProduct() {
        var request = new CreateProductRequest("WATER-500", "Water 500ml", new BigDecimal("2.50"));
        when(repository.existsBySku("WATER-500")).thenReturn(false);
        when(repository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product created = service.create(request);

        assertThat(created.getSku()).isEqualTo("WATER-500");
        assertThat(created.getName()).isEqualTo("Water 500ml");
        assertThat(created.getPrice()).isEqualByComparingTo("2.50");
    }

    @Test
    void create_duplicateSku_throwsDuplicateProductException() {
        var request = new CreateProductRequest("WATER-500", "Water 500ml", new BigDecimal("2.50"));
        when(repository.existsBySku("WATER-500")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(DuplicateProductException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void findAll_returnsAllProducts() {
        List<Product> products = List.of(new Product("SKU-1", "Item 1", new BigDecimal("1.00")));
        when(repository.findAll()).thenReturn(products);

        assertThat(service.findAll()).containsExactlyElementsOf(products);
    }

    @Test
    void getById_existingProduct_returnsProduct() {
        Product product = new Product("SKU-1", "Item 1", new BigDecimal("1.00"));
        when(repository.findById(1L)).thenReturn(Optional.of(product));

        assertThat(service.getById(1L)).isSameAs(product);
    }

    @Test
    void getById_missingProduct_throwsProductNotFoundException() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(ProductNotFoundException.class);
    }
}

