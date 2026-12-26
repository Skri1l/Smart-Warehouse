package com.skr1l.backend.vision;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.unit.DataSize;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class VisionClientTest {

  private static final String RECOGNIZE_URL = "http://vision/recognize";

  @TempDir
  Path directory;

  private MockRestServiceServer server;
  private VisionClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://vision");
    server = MockRestServiceServer.bindTo(builder).build();
    client = new VisionClient(builder.build(), DataSize.ofBytes(10));
  }

  @Test
  void recognizeShouldSendImageAndReturnCount() throws IOException {
    server.expect(requestTo(RECOGNIZE_URL))
      .andExpect(method(HttpMethod.POST))
      .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
      .andRespond(withSuccess("{\"count\":7}", MediaType.APPLICATION_JSON));

    assertEquals(7, client.recognize(image(10)).count());
    server.verify();
  }

  @Test
  void recognizeShouldRejectMissingFile() {
    assertStatus(HttpStatus.BAD_REQUEST, null);
    assertStatus(HttpStatus.BAD_REQUEST, directory.resolve("missing.image"));
    assertStatus(HttpStatus.BAD_REQUEST, directory);
  }

  @Test
  void recognizeShouldRejectEmptyFile() throws IOException {
    assertStatus(HttpStatus.BAD_REQUEST, image(0));
  }

  @Test
  void recognizeShouldRejectTooLargeFile() throws IOException {
    assertStatus(HttpStatus.PAYLOAD_TOO_LARGE, image(11));
  }

  @Test
  void recognizeShouldReportFailedVisionRequest() throws IOException {
    server.expect(requestTo(RECOGNIZE_URL)).andRespond(withServerError());

    assertStatus(HttpStatus.BAD_GATEWAY, image(3));
  }

  @Test
  void recognizeShouldRejectEmptyResponse() throws IOException {
    server.expect(requestTo(RECOGNIZE_URL)).andRespond(withSuccess());

    assertStatus(HttpStatus.BAD_GATEWAY, image(3));
  }

  @ParameterizedTest
  @ValueSource(strings = {"{}", "{\"count\":null}", "{\"count\":-1}"})
  void recognizeShouldRejectInvalidCount(String body) throws IOException {
    server.expect(requestTo(RECOGNIZE_URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

    assertStatus(HttpStatus.BAD_GATEWAY, image(3));
  }

  private void assertStatus(HttpStatus expected, Path path) {
    var exception = assertThrows(ResponseStatusException.class, () -> client.recognize(path));
    assertEquals(expected, exception.getStatusCode());
  }

  private Path image(int size) throws IOException {
    return Files.write(directory.resolve("test.image"), new byte[size]);
  }
}
