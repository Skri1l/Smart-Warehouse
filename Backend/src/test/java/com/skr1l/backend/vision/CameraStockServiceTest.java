package com.skr1l.backend.vision;

import com.skr1l.backend.device.Device;
import com.skr1l.backend.device.enums.DeviceStatus;
import com.skr1l.backend.exception.imageEvent.ImageEventIsNotFoundException;
import com.skr1l.backend.imageEvent.ImageEvent;
import com.skr1l.backend.imageEvent.enums.ImageProcessingStatus;
import com.skr1l.backend.imageEvent.repository.ImageEventRepository;
import com.skr1l.backend.product.Product;
import com.skr1l.backend.recognitionResult.RecognitionResult;
import com.skr1l.backend.recognitionResult.enums.RecognitionStatus;
import com.skr1l.backend.recognitionResult.repository.RecognitionResultRepository;
import com.skr1l.backend.shelf.Shelf;
import com.skr1l.backend.shelfStock.ShelfStock;
import com.skr1l.backend.shelfStock.repository.ShelfStockRepository;
import com.skr1l.backend.stockMovement.StockMovement;
import com.skr1l.backend.stockMovement.enums.StockMovementSource;
import com.skr1l.backend.stockMovement.enums.StockMovementType;
import com.skr1l.backend.stockMovement.repository.StockMovementRepository;
import com.skr1l.backend.vision.dto.CameraImageResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CameraStockServiceTest {

  private static final Long SHELF_ID = 2L;
  private static final Long IMAGE_EVENT_ID = 100L;
  private static final Long RECOGNITION_RESULT_ID = 200L;

  private static final LocalDateTime CAPTURED_AT =
    LocalDateTime.of(2026, 10, 15, 12, 0);

  private static final LocalDateTime RECEIVED_AT =
    CAPTURED_AT.plusSeconds(1);

  private static final String IMAGE_PATH = "/images/test.image";

  @Mock
  private ShelfStockRepository shelfStockRepository;

  @Mock
  private ImageEventRepository imageEventRepository;

  @Mock
  private RecognitionResultRepository recognitionResultRepository;

  @Mock
  private StockMovementRepository stockMovementRepository;

  @InjectMocks
  private CameraStockService service;

  private Device device;
  private Shelf shelf;
  private Product product;
  private ShelfStock stock;
  private ImageEvent event;

  @BeforeEach
  void setUp() {
    shelf = new Shelf();
    shelf.setId(SHELF_ID);

    product = new Product();

    device = new Device();
    device.setStatus(DeviceStatus.ACTIVE);
    device.setShelf(shelf);

    stock = new ShelfStock();
    stock.setShelf(shelf);
    stock.setProduct(product);
    stock.setQuantity(10);

    event = new ImageEvent();
    event.setId(IMAGE_EVENT_ID);
    event.setDevice(device);
    event.setShelf(shelf);
    event.setImagePath(IMAGE_PATH);
    event.setCapturedAt(CAPTURED_AT);
    event.setReceivedAt(RECEIVED_AT);
    event.setImageProcessingStatus(
      ImageProcessingStatus.PROCESSING
    );
  }

  @ParameterizedTest
  @ValueSource(ints = {15, 4, 0, 10})
  void apply_shouldUpdateStockAndSaveRecognition(int count) {
    prepareValidState();

    when(recognitionResultRepository.save(any(RecognitionResult.class)))
      .thenAnswer(invocation -> {
        RecognitionResult result = invocation.getArgument(0);
        result.setId(RECOGNITION_RESULT_ID);
        return result;
      });

    int expectedDelta = count - 10;
    LocalDateTime before = LocalDateTime.now();

    CameraImageResponseDto response = apply(count);

    LocalDateTime after = LocalDateTime.now();

    assertThat(response)
      .usingRecursiveComparison()
      .isEqualTo(new CameraImageResponseDto(
        IMAGE_EVENT_ID,
        RECOGNITION_RESULT_ID,
        SHELF_ID,
        10,
        count,
        expectedDelta
      ));

    assertEquals(count, stock.getQuantity());
    assertEquals(RECEIVED_AT, device.getLastSeenAt());

    verify(imageEventRepository).findById(IMAGE_EVENT_ID);
    verify(imageEventRepository, never()).save(any(ImageEvent.class));

    assertSame(device, event.getDevice());
    assertSame(shelf, event.getShelf());
    assertEquals(IMAGE_PATH, event.getImagePath());
    assertEquals(CAPTURED_AT, event.getCapturedAt());
    assertEquals(RECEIVED_AT, event.getReceivedAt());

    assertEquals(
      ImageProcessingStatus.PROCESSED,
      event.getImageProcessingStatus()
    );

    ArgumentCaptor<RecognitionResult> resultCaptor =
      ArgumentCaptor.forClass(RecognitionResult.class);

    verify(recognitionResultRepository).save(resultCaptor.capture());

    RecognitionResult result = resultCaptor.getValue();

    assertSame(event, result.getImageEvent());
    assertSame(product, result.getProduct());
    assertEquals(count, result.getDetectedQuantity());
    assertEquals(expectedDelta, result.getQuantityDelta());
    assertNull(result.getConfidence());
    assertEquals(RecognitionStatus.CONFIRMED, result.getStatus());

    if (expectedDelta == 0) {
      verifyNoInteractions(stockMovementRepository);
    } else {
      ArgumentCaptor<StockMovement> movementCaptor =
        ArgumentCaptor.forClass(StockMovement.class);

      verify(stockMovementRepository).save(movementCaptor.capture());

      StockMovement movement = movementCaptor.getValue();

      assertSame(product, movement.getProduct());
      assertSame(shelf, movement.getShelf());
      assertSame(event, movement.getImageEvent());
      assertEquals(expectedDelta, movement.getQuantityDelta());
      assertEquals(StockMovementType.ADJUSTMENT, movement.getType());
      assertEquals(StockMovementSource.CAMERA, movement.getSource());

      assertNotNull(movement.getCreatedAt());
      assertFalse(movement.getCreatedAt().isBefore(before));
      assertFalse(movement.getCreatedAt().isAfter(after));
    }
  }

  @Test
  void apply_shouldRejectNegativeCount() {
    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> apply(-1)
    );

    assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());

    assertEquals(
      "Vision service returned a negative count",
      exception.getReason()
    );

    verifyNoInteractions(
      shelfStockRepository,
      imageEventRepository,
      recognitionResultRepository,
      stockMovementRepository
    );
  }

  @Test
  void apply_shouldThrowWhenImageEventDoesNotExist() {
    when(imageEventRepository.findById(IMAGE_EVENT_ID))
      .thenReturn(Optional.empty());

    assertThrows(
      ImageEventIsNotFoundException.class,
      () -> apply(15)
    );

    verify(imageEventRepository).findById(IMAGE_EVENT_ID);

    verifyNoInteractions(
      shelfStockRepository,
      recognitionResultRepository,
      stockMovementRepository
    );
  }

  @ParameterizedTest
  @EnumSource(
    value = DeviceStatus.class,
    mode = EnumSource.Mode.EXCLUDE,
    names = "ACTIVE"
  )
  void apply_shouldRejectInactiveDevice(DeviceStatus status) {
    device.setStatus(status);

    when(imageEventRepository.findById(IMAGE_EVENT_ID))
      .thenReturn(Optional.of(event));

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> apply(15)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    assertEquals("Device is inactive", exception.getReason());
    assertNull(device.getLastSeenAt());

    assertEquals(
      ImageProcessingStatus.PROCESSING,
      event.getImageProcessingStatus()
    );

    assertEquals(10, stock.getQuantity());

    verifyNoInteractions(
      shelfStockRepository,
      recognitionResultRepository,
      stockMovementRepository
    );
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 2})
  void apply_shouldRejectShelfWithoutExactlyOneStock(int stockCount) {
    when(imageEventRepository.findById(IMAGE_EVENT_ID))
      .thenReturn(Optional.of(event));

    List<ShelfStock> stocks = IntStream.range(0, stockCount)
      .mapToObj(index -> new ShelfStock())
      .toList();

    when(shelfStockRepository.findAllByShelfId(SHELF_ID))
      .thenReturn(stocks);

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> apply(15)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

    assertEquals(
      "Camera processing requires exactly one stock record on the shelf",
      exception.getReason()
    );

    assertNull(device.getLastSeenAt());

    assertEquals(
      ImageProcessingStatus.PROCESSING,
      event.getImageProcessingStatus()
    );

    assertEquals(10, stock.getQuantity());

    verify(imageEventRepository, never()).save(any(ImageEvent.class));

    verifyNoInteractions(
      recognitionResultRepository,
      stockMovementRepository
    );
  }

  @Test
  void apply_shouldRejectAlreadyProcessedOrOlderImage() {
    when(imageEventRepository.findById(IMAGE_EVENT_ID))
      .thenReturn(Optional.of(event));

    when(shelfStockRepository.findAllByShelfId(SHELF_ID))
      .thenReturn(List.of(stock));

    when(imageEventRepository
      .existsByShelfIdAndImageProcessingStatusAndCapturedAtGreaterThanEqual(
        SHELF_ID,
        ImageProcessingStatus.PROCESSED,
        CAPTURED_AT
      )).thenReturn(true);

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> apply(15)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

    assertEquals(
      "An image with the same or a later capture time was already processed",
      exception.getReason()
    );

    assertEquals(10, stock.getQuantity());
    assertNull(device.getLastSeenAt());

    assertEquals(
      ImageProcessingStatus.PROCESSING,
      event.getImageProcessingStatus()
    );

    verify(imageEventRepository, never()).save(any(ImageEvent.class));

    verifyNoInteractions(
      recognitionResultRepository,
      stockMovementRepository
    );
  }

  private void prepareValidState() {
    when(imageEventRepository.findById(IMAGE_EVENT_ID))
      .thenReturn(Optional.of(event));

    when(shelfStockRepository.findAllByShelfId(SHELF_ID))
      .thenReturn(List.of(stock));

    when(imageEventRepository
      .existsByShelfIdAndImageProcessingStatusAndCapturedAtGreaterThanEqual(
        SHELF_ID,
        ImageProcessingStatus.PROCESSED,
        CAPTURED_AT
      )).thenReturn(false);
  }

  private CameraImageResponseDto apply(int count) {
    return service.apply(IMAGE_EVENT_ID, count);
  }
}
