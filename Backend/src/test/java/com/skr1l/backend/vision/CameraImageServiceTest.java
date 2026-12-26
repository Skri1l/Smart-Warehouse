package com.skr1l.backend.vision;

import com.skr1l.backend.device.repository.DeviceRepository;
import com.skr1l.backend.exception.deviceExceptions.DeviceIsNotFoundException;
import com.skr1l.backend.imageEvent.dto.ImageEventRequestDto;
import com.skr1l.backend.imageEvent.service.ImageEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CameraImageServiceTest {

  private static final Long DEVICE_ID = 1L;
  private static final Long IMAGE_EVENT_ID = 10L;

  private static final LocalDateTime CAPTURED_AT =
    LocalDateTime.of(2026, 10, 15, 12, 0);

  @Mock
  private ImageEventService imageEventService;

  @Mock
  private DeviceRepository deviceRepository;

  @TempDir
  Path tempDirectory;

  private CameraImageService service;
  private Path imageDirectory;
  private MockMultipartFile file;

  @BeforeEach
  void setUp() {
    imageDirectory = tempDirectory.resolve("images");

    service = new CameraImageService(
      deviceRepository,
      imageDirectory.toString(),
      imageEventService
    );

    file = new MockMultipartFile(
      "file",
      "camera.jpg",
      "image/jpeg",
      new byte[]{1, 2, 3}
    );
  }

  @Test
  void process_shouldSaveImageAndReturnEventId()
    throws IOException {

    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(true);

    when(imageEventService.createCameraImageEvent(
      any(ImageEventRequestDto.class)
    )).thenReturn(IMAGE_EVENT_ID);

    Long actual = service.process(
      DEVICE_ID, CAPTURED_AT, file
    );

    ArgumentCaptor<ImageEventRequestDto> dtoCaptor =
      ArgumentCaptor.forClass(ImageEventRequestDto.class);

    verify(imageEventService)
      .createCameraImageEvent(dtoCaptor.capture());

    ImageEventRequestDto dto = dtoCaptor.getValue();

    Path savedImage = Path.of(dto.imagePath());

    assertEquals(IMAGE_EVENT_ID, actual);
    assertEquals(DEVICE_ID, dto.deviceId());
    assertEquals(CAPTURED_AT, dto.capturedAt());
    assertEquals(imageDirectory, savedImage.getParent());

    assertTrue(
      savedImage.getFileName().toString().endsWith(".image")
    );

    assertArrayEquals(
      file.getBytes(),
      Files.readAllBytes(savedImage)
    );

    assertImageCount(1);
  }

  @Test
  void process_shouldThrowWhenDeviceDoesNotExist() {
    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(false);

    DeviceIsNotFoundException exception = assertThrows(
      DeviceIsNotFoundException.class,
      () -> service.process(DEVICE_ID, CAPTURED_AT, file)
    );

    assertEquals(
      "Device not found: " + DEVICE_ID,
      exception.getMessage()
    );

    verifyNoInteractions(imageEventService);
    assertFalse(Files.exists(imageDirectory));
  }

  @Test
  void process_shouldRejectEmptyImage() {
    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(true);

    MockMultipartFile emptyFile = new MockMultipartFile(
      "file",
      "empty.jpg",
      "image/jpeg",
      new byte[0]
    );

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> service.process(
        DEVICE_ID, CAPTURED_AT, emptyFile
      )
    );

    assertEquals(
      HttpStatus.BAD_REQUEST,
      exception.getStatusCode()
    );

    assertEquals("Image is empty", exception.getReason());

    verifyNoInteractions(imageEventService);
    assertFalse(Files.exists(imageDirectory));
  }

  @Test
  void process_shouldReturnInternalServerErrorWhenReadingFails()
    throws IOException {

    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(true);

    MultipartFile brokenFile = mock(MultipartFile.class);

    IOException failure =
      new IOException("Cannot read image");

    when(brokenFile.isEmpty()).thenReturn(false);
    when(brokenFile.getInputStream()).thenThrow(failure);

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> service.process(
        DEVICE_ID, CAPTURED_AT, brokenFile
      )
    );

    assertEquals(
      HttpStatus.INTERNAL_SERVER_ERROR,
      exception.getStatusCode()
    );

    assertEquals(
      "Cannot save camera image",
      exception.getReason()
    );

    assertSame(failure, exception.getCause());

    verifyNoInteractions(imageEventService);
    assertImageCount(0);
  }

  @Test
  void process_shouldReturnInternalServerErrorWhenDirectoryCannotBeCreated()
    throws IOException {

    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(true);

    Files.writeString(imageDirectory, "blocking file");

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> service.process(DEVICE_ID, CAPTURED_AT, file)
    );

    assertEquals(
      HttpStatus.INTERNAL_SERVER_ERROR,
      exception.getStatusCode()
    );

    assertEquals(
      "Cannot save camera image",
      exception.getReason()
    );

    assertInstanceOf(
      IOException.class,
      exception.getCause()
    );

    assertEquals(
      "blocking file",
      Files.readString(imageDirectory)
    );

    verifyNoInteractions(imageEventService);
  }

  @Test
  void process_shouldDeleteImageWhenEventCreationFails()
    throws IOException {

    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(true);

    RuntimeException failure =
      new RuntimeException("Image event creation failed");

    when(imageEventService.createCameraImageEvent(
      any(ImageEventRequestDto.class)
    )).thenThrow(failure);

    RuntimeException exception = assertThrows(
      RuntimeException.class,
      () -> service.process(DEVICE_ID, CAPTURED_AT, file)
    );

    assertSame(failure, exception);

    verify(imageEventService)
      .createCameraImageEvent(any(ImageEventRequestDto.class));

    assertImageCount(0);
  }

  private void assertImageCount(long expected)
    throws IOException {

    try (var images = Files.list(imageDirectory)) {
      assertEquals(expected, images.count());
    }
  }

  @Test
  void process_shouldKeepOriginalErrorWhenImageCannotBeDeleted() {
    when(deviceRepository.existsById(DEVICE_ID))
      .thenReturn(true);

    RuntimeException failure =
      new RuntimeException("Image event creation failed");

    when(imageEventService.createCameraImageEvent(
      any(ImageEventRequestDto.class)
    )).thenAnswer(invocation -> {
      ImageEventRequestDto dto = invocation.getArgument(0);
      Path image = Path.of(dto.imagePath());
      Files.delete(image);
      Files.createDirectory(image);
      Files.writeString(image.resolve("content"), "not empty");
      throw failure;
    });

    RuntimeException exception = assertThrows(
      RuntimeException.class,
      () -> service.process(DEVICE_ID, CAPTURED_AT, file)
    );

    assertSame(failure, exception);
  }
}
