package com.skr1l.backend.vision;

import com.skr1l.backend.device.repository.DeviceRepository;
import com.skr1l.backend.exception.deviceExceptions.DeviceIsNotFoundException;
import com.skr1l.backend.imageEvent.dto.ImageEventRequestDto;
import com.skr1l.backend.imageEvent.service.ImageEventService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
public class CameraImageService {

  private final DeviceRepository deviceRepository;
  private final Path imageDirectory;
  private final ImageEventService imageEventService;

  public CameraImageService(DeviceRepository deviceRepository,
                            @Value("${vision.image-directory}") String imageDirectory,
                            ImageEventService imageEventService) {

    this.deviceRepository = deviceRepository;
    this.imageDirectory = Path.of(imageDirectory)
      .toAbsolutePath()
      .normalize();
    this.imageEventService = imageEventService;
  }

  public Long process(Long deviceId, LocalDateTime capturedAt, MultipartFile file) {

    if (!deviceRepository.existsById(deviceId)) {
      throw new DeviceIsNotFoundException("Device not found: " + deviceId);
    }

    if (file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image is empty");
    }

    Path imagePath = imageDirectory.resolve(UUID.randomUUID() + ".image");

    try {
      Files.createDirectories(imageDirectory);

      try (InputStream input = file.getInputStream()) {
        Files.copy(input, imagePath);
      }

      ImageEventRequestDto dto = new ImageEventRequestDto(deviceId, imagePath.toString(), capturedAt);
      return imageEventService.createCameraImageEvent(dto);

    } catch (IOException exception) {
      deleteImage(imagePath);

      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot save camera image", exception);

    } catch (RuntimeException exception) {
      deleteImage(imagePath);

      throw exception;
    }
  }

  private void deleteImage(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException exception) {
      log.warn("Cannot delete camera image {}", path, exception);
    }
  }
}
