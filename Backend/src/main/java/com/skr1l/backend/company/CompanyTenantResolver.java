package com.skr1l.backend.company;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.function.Supplier;

public class CompanyTenantResolver implements CurrentTenantIdentifierResolver<String> {

  public static final String NO_COMPANY = "__no_company__";
  public static final String SYSTEM = "__system__";

  private static final ThreadLocal<String> COMPANY_CONTEXT = new ThreadLocal<>();

  private static final ThreadLocal<Boolean> SYSTEM_MODE = ThreadLocal.withInitial(() -> false);

  @Override
  public String resolveCurrentTenantIdentifier() {
    if (SYSTEM_MODE.get()) {
      return SYSTEM;
    }

    String companyAlias = COMPANY_CONTEXT.get();
    if (companyAlias != null) {
      return companyAlias;
    }

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    if (authentication instanceof JwtAuthenticationToken token) {
      return CompanyClaims.companyOf(token.getToken()).orElse(NO_COMPANY);
    }
    return NO_COMPANY;
  }

  @Override
  public boolean validateExistingCurrentSessions() {
    return false;
  }

  @Override
  public boolean isRoot(String tenantId) {
    return SYSTEM.equals(tenantId);
  }

  public static <T> T asSystem(Supplier<T> action) {
    boolean previous = SYSTEM_MODE.get();
    SYSTEM_MODE.set(true);
    try {
      return action.get();
    } finally {
      SYSTEM_MODE.set(previous);
    }
  }

  public static <T> T asCompany(String companyAlias, Supplier<T> action) {

    if (companyAlias == null || companyAlias.isBlank()
      || SYSTEM.equals(companyAlias) || NO_COMPANY.equals(companyAlias)){
      throw new IllegalArgumentException("You have no company");
    }
    String previous = COMPANY_CONTEXT.get();
    COMPANY_CONTEXT.set(companyAlias);
    try {
      return action.get();
    } finally {
      if (previous == null){
        COMPANY_CONTEXT.remove();
      }else{
        COMPANY_CONTEXT.set(previous);
      }
    }
  }
}
