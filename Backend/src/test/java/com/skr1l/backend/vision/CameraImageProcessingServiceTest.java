package com.skr1l.backend.vision;

import com.skr1l.backend.exception.imageEvent.ImageEventIsNotFoundException;
import com.skr1l.backend.imageEvent.ImageEvent;
import com.skr1l.backend.imageEvent.enums.ImageProcessingStatus;
import com.skr1l.backend.imageEvent.repository.ImageEventRepository;
import com.skr1l.backend.imageEvent.service.ImageEventService;
import com.skr1l.backend.shelf.Shelf;
import com.skr1l.backend.vision.dto.VisionResponseDto;
import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CameraImageProcessingServiceTest {

  private static final ImageEventMessage MESSAGE = new ImageEventMessage(40L, 30L, "kfc");
  private static final Path IMAGE = Path.of("images", "test.image");

  @Mock
  private ImageEventRepository imageEventRepository;

  @Mock
  private ImageEventService imageEventService;

  @Mock
  private VisionClient visionClient;

  @Mock
  private CameraStockService cameraStockService;

  @InjectMocks
  private CameraImageProcessingService service;

  private ImageEvent event;

  @BeforeEach
  void setUp() {
    Shelf shelf = new Shelf();
    shelf.setId(30L);

    event = new ImageEvent();
    event.setId(40L);
    event.setShelf(shelf);
    event.setImagePath(IMAGE.toString());
    event.setImageProcessingStatus(ImageProcessingStatus.RECEIVED);
    ReflectionTestUtils.setField(event, "companyAlias", "kfc");
  }

  @Test
  void processShouldRecognizeImageAndApplyCount() {
    when(imageEventRepository.findById(40L)).thenReturn(Optional.of(event));
    when(visionClient.recognize(IMAGE)).thenReturn(new VisionResponseDto(7));

    service.process(MESSAGE);

    InOrder order = inOrder(imageEventService, visionClient, cameraStockService);
    order.verify(imageEventService).markAsProcessing(40L);
    order.verify(visionClient).recognize(IMAGE);
    order.verify(cameraStockService).apply(40L, 7);
  }

  @Test
  void processShouldSkipAlreadyProcessedEvent() {
    event.setImageProcessingStatus(ImageProcessingStatus.PROCESSED);
    when(imageEventRepository.findById(40L)).thenReturn(Optional.of(event));

    service.process(MESSAGE);

    verifyNoInteractions(imageEventService, visionClient, cameraStockService);
  }

  @Test
  void processShouldRejectUnknownEvent() {
    when(imageEventRepository.findById(40L)).thenReturn(Optional.empty());

    assertThrows(ImageEventIsNotFoundException.class, () -> service.process(MESSAGE));
    verifyNoInteractions(imageEventService, visionClient, cameraStockService);
  }

  @Test
  void processShouldRejectMessageForAnotherShelf() {
    when(imageEventRepository.findById(40L)).thenReturn(Optional.of(event));

    var exception = assertThrows(IllegalStateException.class,
      () -> service.process(new ImageEventMessage(40L, 31L, "kfc")));

    assertEquals("Shelf ID mismatch", exception.getMessage());
    verifyNoInteractions(imageEventService, visionClient, cameraStockService);
  }

  @Test
  void processShouldRejectMessageOfAnotherCompany() {
    when(imageEventRepository.findById(40L)).thenReturn(Optional.of(event));

    var exception = assertThrows(IllegalStateException.class,
      () -> service.process(new ImageEventMessage(40L, 30L, "mcdonalds")));

    assertEquals("Company mismatch", exception.getMessage());
    verifyNoInteractions(imageEventService, visionClient, cameraStockService);
  }

  @Test
  void processShouldNotChangeStockWhenVisionFails() {
    when(imageEventRepository.findById(40L)).thenReturn(Optional.of(event));
    when(visionClient.recognize(IMAGE)).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY));

    assertThrows(ResponseStatusException.class, () -> service.process(MESSAGE));
    verifyNoInteractions(cameraStockService);
  }
}
