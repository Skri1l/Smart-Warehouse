package com.skr1l.backend.company;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TenantIsolationIntegrationTest {

  private static final String MCD = "Bearer mcd-admin-token";
  private static final String KFC = "Bearer kfc-admin-token";

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private JwtDecoder jwtDecoder;

  private String suffix;

  @BeforeEach
  void setUp() {
    when(jwtDecoder.decode("mcd-admin-token")).thenReturn(jwt("mcd-admin-token", "mcdonalds"));
    when(jwtDecoder.decode("kfc-admin-token")).thenReturn(jwt("kfc-admin-token", "kfc"));
    suffix = UUID.randomUUID().toString().substring(0, 8);
  }

  @Test
  void adminShouldNotSeeOrChangeWarehouseOfAnotherCompany() throws Exception {
    long warehouseId = createWarehouse(MCD, "McD main " + suffix);

    mockMvc.perform(get("/warehouses/" + warehouseId).header("Authorization", MCD))
      .andExpect(status().isOk());

    mockMvc.perform(get("/warehouses/" + warehouseId).header("Authorization", KFC))
      .andExpect(status().isNotFound());
    mockMvc.perform(get("/warehouses").header("Authorization", KFC))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[*].id", not(hasItem((int) warehouseId))));
    mockMvc.perform(put("/warehouses/" + warehouseId).header("Authorization", KFC)
        .contentType(MediaType.APPLICATION_JSON)
        .content(json(Map.of("name", "stolen " + suffix, "address", "Vilnius"))))
      .andExpect(status().isNotFound());
    mockMvc.perform(delete("/warehouses/" + warehouseId).header("Authorization", KFC))
      .andExpect(status().isNotFound());

    mockMvc.perform(get("/warehouses/" + warehouseId).header("Authorization", MCD))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.name").value("McD main " + suffix));
  }

  @Test
  void adminShouldSeeOnlyWarehousesOfOwnCompany() throws Exception {
    createWarehouse(MCD, "McD only " + suffix);
    createWarehouse(KFC, "KFC only " + suffix);

    mockMvc.perform(get("/warehouses").header("Authorization", KFC))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[*].name", hasItem("KFC only " + suffix)))
      .andExpect(jsonPath("$[*].name", not(hasItem("McD only " + suffix))));
  }

  @Test
  void adminShouldNotAddRackToWarehouseOfAnotherCompany() throws Exception {
    long warehouseId = createWarehouse(MCD, "McD racks " + suffix);

    mockMvc.perform(post("/racks/warehouse/" + warehouseId).header("Authorization", KFC)
        .contentType(MediaType.APPLICATION_JSON)
        .content(json(Map.of("label", "R-" + suffix, "warehouseId", warehouseId))))
      .andExpect(status().isNotFound());

    mockMvc.perform(post("/racks/warehouse/" + warehouseId).header("Authorization", MCD)
        .contentType(MediaType.APPLICATION_JSON)
        .content(json(Map.of("label", "R-" + suffix, "warehouseId", warehouseId))))
      .andExpect(status().isCreated());

    mockMvc.perform(get("/racks").header("Authorization", KFC))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[*].label", everyItem(not("R-" + suffix))));
  }

  @Test
  void sameSkuShouldBeAllowedInDifferentCompaniesButNotTwiceInOne() throws Exception {
    String sku = "SKU-" + suffix;

    createProduct(MCD, sku, "McD cola");
    createProduct(KFC, sku, "KFC cola");

    mockMvc.perform(post("/products").header("Authorization", KFC)
        .contentType(MediaType.APPLICATION_JSON)
        .content(json(Map.of("sku", sku, "name", "duplicate"))))
      .andExpect(status().isConflict());

    mockMvc.perform(get("/products/sku/" + sku).header("Authorization", MCD))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.name").value("McD cola"));
    mockMvc.perform(get("/products/sku/" + sku).header("Authorization", KFC))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.name").value("KFC cola"));
  }

  @Test
  void stockQueryShouldIgnoreProductsOfAnotherCompany() throws Exception {
    String sku = "STOCK-" + suffix;
    createProduct(MCD, sku, "McD fries");

    mockMvc.perform(get("/stocks").param("sku", sku).header("Authorization", MCD))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].productRemains").value(0));
    mockMvc.perform(get("/stocks").param("sku", sku).header("Authorization", KFC))
      .andExpect(status().isBadRequest());
  }

  private long createWarehouse(String token, String name) throws Exception {
    String body = mockMvc.perform(post("/warehouses").header("Authorization", token)
        .contentType(MediaType.APPLICATION_JSON)
        .content(json(Map.of("name", name, "address", "Vilnius " + suffix))))
      .andExpect(status().isCreated())
      .andReturn().getResponse().getContentAsString();
    return Long.parseLong(body);
  }

  private void createProduct(String token, String sku, String name) throws Exception {
    mockMvc.perform(post("/products").header("Authorization", token)
        .contentType(MediaType.APPLICATION_JSON)
        .content(json(Map.of("sku", sku, "name", name))))
      .andExpect(status().isCreated());
  }

  private String json(Map<String, Object> fields) {
    StringBuilder json = new StringBuilder("{");
    fields.forEach((key, value) -> {
      if (json.length() > 1) {
        json.append(',');
      }
      json.append('"').append(key).append("\":");
      json.append(value instanceof String ? "\"" + value + "\"" : String.valueOf(value));
    });
    return json.append('}').toString();
  }

  private Jwt jwt(String value, String company) {
    return Jwt.withTokenValue(value)
      .header("alg", "RS256")
      .subject(company + "-admin-id")
      .claim("preferred_username", company + "-admin")
      .claim("realm_access", Map.of("roles", List.of("ADMIN")))
      .claim("organization", List.of(company))
      .issuedAt(Instant.now())
      .expiresAt(Instant.now().plusSeconds(300))
      .build();
  }
}
