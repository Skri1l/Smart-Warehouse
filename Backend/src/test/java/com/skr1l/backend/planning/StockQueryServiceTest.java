package com.skr1l.backend.planning;

import com.skr1l.backend.company.CompanyContext;
import com.skr1l.backend.shelfStock.repository.ShelfStockRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockQueryServiceTest {

  @Mock
  private ShelfStockRepository shelfStockRepository;

  @Mock
  private CompanyContext companyContext;

  @InjectMocks
  private StockQueryService service;

  @Test
  void getStocksShouldReturnTotalsOfTheCompany() {
    when(companyContext.currentCompany()).thenReturn("kfc");
    when(shelfStockRepository.findStockTotalsBySkus(List.of("COLA"), "kfc"))
      .thenReturn(List.of(new StockTotal("COLA", 15L)));

    assertEquals(List.of(new ProductStockResponseDto("COLA", 15)), service.getStocks(List.of("COLA")));
  }

  @Test
  void getStocksShouldRejectUnknownSku() {
    when(companyContext.currentCompany()).thenReturn("kfc");
    when(shelfStockRepository.findStockTotalsBySkus(List.of("COLA", "GHOST"), "kfc"))
      .thenReturn(List.of(new StockTotal("COLA", 15L)));

    var exception = assertThrows(ResponseStatusException.class, () -> service.getStocks(List.of("COLA", "GHOST")));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @MethodSource("invalidSkus")
  void getStocksShouldRejectInvalidSkus(List<String> skus) {
    var exception = assertThrows(ResponseStatusException.class, () -> service.getStocks(skus));

    assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    verifyNoInteractions(shelfStockRepository);
  }

  static Stream<List<String>> invalidSkus() {
    return Stream.of(Arrays.asList("COLA", null), List.of("COLA", " "));
  }

  private record StockTotal(String sku, Long quantity) implements ProductStockSummary {

    @Override
    public String getProductSKU() {
      return sku;
    }

    @Override
    public Long getTotalQuantity() {
      return quantity;
    }
  }
}
