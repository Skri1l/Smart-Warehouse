package com.skr1l.backend.vision;

import com.skr1l.backend.exception.imageEvent.ImageEventIsNotFoundException;
import com.skr1l.backend.imageEvent.ImageEvent;
import com.skr1l.backend.imageEvent.enums.ImageProcessingStatus;
import com.skr1l.backend.imageEvent.repository.ImageEventRepository;
import com.skr1l.backend.imageEvent.service.ImageEventService;
import com.skr1l.backend.vision.dto.VisionResponseDto;
import com.skr1l.backend.vision.kafka.dto.ImageEventMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CameraImageProcessingService {

  private final ImageEventRepository imageEventRepository;

  private final ImageEventService imageEventService;

  private final VisionClient visionClient;

  private final CameraStockService cameraStockService;

  public void process(ImageEventMessage message) {

    Long id = message.imageEventId();

    ImageEvent event = imageEventRepository.findById(id)
      .orElseThrow(() -> new ImageEventIsNotFoundException("Image event not found: " + id));

    if (!Objects.equals(event.getShelf().getId(), message.shelfId())){
      throw new IllegalStateException("Shelf ID mismatch");
    }

    if(!Objects.equals(event.getCompanyAlias(), message.companyAlias())) {
      throw new IllegalStateException("Company mismatch");
    }

    if (event.getImageProcessingStatus() == ImageProcessingStatus.PROCESSED){
      return;
    }

    imageEventService.markAsProcessing(id);

    String imagePath = event.getImagePath();

    Path path = Path.of(imagePath);

    VisionResponseDto dto = visionClient.recognize(path);

    cameraStockService.apply(id, dto.count());
  }
}
