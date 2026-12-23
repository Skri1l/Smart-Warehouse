package com.skr1l.backend.company;

import com.skr1l.backend.company.controller.CompanyMemberController;
import com.skr1l.backend.company.dto.CompanyMemberDto;
import com.skr1l.backend.company.service.CompanyMemberService;
import com.skr1l.backend.user.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CompanyMemberControllerTest {

  @Mock
  private CompanyMemberService companyMemberService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new CompanyMemberController(companyMemberService)).build();
  }

  @Test
  void getMembersShouldReturnMembers() throws Exception {
    when(companyMemberService.getMembers())
      .thenReturn(List.of(new CompanyMemberDto("u1", "anna", "a@kfc", UserRole.MANAGER)));

    mockMvc.perform(get("/company/members"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].id").value("u1"))
      .andExpect(jsonPath("$[0].username").value("anna"))
      .andExpect(jsonPath("$[0].role").value("MANAGER"));
  }

  @Test
  void changeRoleShouldReturnUpdatedMember() throws Exception {
    when(companyMemberService.changeRole("u1", UserRole.WORKER))
      .thenReturn(new CompanyMemberDto("u1", "anna", "a@kfc", UserRole.WORKER));

    mockMvc.perform(put("/company/members/u1/role")
        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"WORKER\"}"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.role").value("WORKER"));
  }

  @Test
  void changeRoleShouldRejectMissingRole() throws Exception {
    mockMvc.perform(put("/company/members/u1/role").contentType(MediaType.APPLICATION_JSON).content("{}"))
      .andExpect(status().isBadRequest());

    verifyNoInteractions(companyMemberService);
  }

  @Test
  void revokeRolesShouldReturnNoContent() throws Exception {
    mockMvc.perform(delete("/company/members/u1/role"))
      .andExpect(status().isNoContent());

    verify(companyMemberService).revokeRoles("u1");
  }
}
