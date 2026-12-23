package com.skr1l.backend.auth;

import com.skr1l.backend.auth.session.SessionCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionCookieTest {

  @Test
  void readShouldReturnTokenFromSessionCookie() {
    assertEquals(Optional.of("token"), SessionCookie.read(request(
      new Cookie("other", "value"), new Cookie(SessionCookie.NAME, "token"))));
  }

  @Test
  void readShouldIgnoreBlankSessionCookie() {
    assertEquals(Optional.empty(), SessionCookie.read(request(new Cookie(SessionCookie.NAME, ""))));
  }

  @Test
  void readShouldReturnEmptyWithoutCookies() {
    assertEquals(Optional.empty(), SessionCookie.read(new MockHttpServletRequest()));
  }

  private MockHttpServletRequest request(Cookie... cookies) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setCookies(cookies);
    return request;
  }
}
