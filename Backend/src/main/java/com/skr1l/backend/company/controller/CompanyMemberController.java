package com.skr1l.backend.company.controller;

import com.skr1l.backend.company.dto.CompanyMemberDto;
import com.skr1l.backend.company.dto.RoleChangeRequestDto;
import com.skr1l.backend.company.service.CompanyMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Company members", description = "Company admin approves registered users and manages their roles")
@RestController
@RequiredArgsConstructor
@RequestMapping("/company/members")
public class CompanyMemberController {

  private final CompanyMemberService companyMemberService;

  @Operation(summary = "List members of the admin's company with their roles; role is null for users waiting for approval")
  @ApiResponse(responseCode = "200", description = "Members returned")
  @GetMapping
  public ResponseEntity<List<CompanyMemberDto>> getMembers() {
    return ResponseEntity.ok(companyMemberService.getMembers());
  }

  @Operation(summary = "Give a company member exactly one role")
  @ApiResponse(responseCode = "200", description = "Role changed")
  @ApiResponse(responseCode = "404", description = "The user is not a member of the admin's company")
  @ApiResponse(responseCode = "409", description = "An admin cannot change their own role")
  @PutMapping("/{userId}/role")
  public ResponseEntity<CompanyMemberDto> changeRole(@PathVariable String userId,
                                                     @Valid @RequestBody RoleChangeRequestDto request) {
    return ResponseEntity.ok(companyMemberService.changeRole(userId, request.role()));
  }

  @Operation(summary = "Take all roles away from a company member")
  @ApiResponse(responseCode = "204", description = "Roles removed")
  @ApiResponse(responseCode = "404", description = "The user is not a member of the admin's company")
  @ApiResponse(responseCode = "409", description = "An admin cannot change their own role")
  @DeleteMapping("/{userId}/role")
  public ResponseEntity<Void> revokeRoles(@PathVariable String userId) {
    companyMemberService.revokeRoles(userId);
    return ResponseEntity.noContent().build();
  }
}
