package com.skr1l.backend.company;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CompanyContext {

  public String currentCompany() {
    return currentToken()
      .flatMap(token -> CompanyClaims.companyOf(token.getToken()))
      .orElseThrow(() -> new AccessDeniedException("The user does not belong to a company"));
  }

  public String currentUserId() {
    return currentToken()
      .map(token -> token.getToken().getSubject())
      .orElseThrow(() -> new AccessDeniedException("No authenticated user"));
  }

  private Optional<JwtAuthenticationToken> currentToken() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken token) {
      return Optional.of(token);
    }
    return Optional.empty();
  }
}
