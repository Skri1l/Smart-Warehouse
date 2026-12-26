package com.skr1l.backend.device;

import com.skr1l.backend.device.controller.DeviceImageController;
import com.skr1l.backend.vision.CameraImageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DeviceImageControllerTest {

  @Mock
  private CameraImageService cameraImageService;

  private MockMvc mockMvc;
  private MockMultipartFile file;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new DeviceImageController(cameraImageService)).build();
    file = new MockMultipartFile("file", "camera.jpg", "image/jpeg", new byte[]{1, 2, 3});
  }

  @Test
  void uploadImageShouldReturnAcceptedAndEventId() throws Exception {
    when(cameraImageService.process(30L, LocalDateTime.of(2026, 12, 23, 10, 15), file)).thenReturn(40L);

    mockMvc.perform(multipart("/devices/30/images").file(file).param("capturedAt", "2026-12-23T10:15:00"))
      .andExpect(status().isAccepted())
      .andExpect(content().string("40"));
  }

  @Test
  void uploadImageShouldRejectMissingCaptureTime() throws Exception {
    mockMvc.perform(multipart("/devices/30/images").file(file))
      .andExpect(status().isBadRequest());

    verifyNoInteractions(cameraImageService);
  }
}
