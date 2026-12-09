package com.portfolio.ecommerce.user.controller;

import com.portfolio.ecommerce.security.SecurityUtils;
import com.portfolio.ecommerce.user.dto.AddressRequest;
import com.portfolio.ecommerce.user.dto.AddressResponse;
import com.portfolio.ecommerce.user.dto.UserRequest;
import com.portfolio.ecommerce.user.dto.UserResponse;
import com.portfolio.ecommerce.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Controller de usuários: valida a entrada e delega as regras ao UserService. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    private UUID currentUserId() {
        return UUID.fromString(SecurityUtils.currentUserId());
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> getProfile() {
        return ResponseEntity.ok(userService.findById(currentUserId()));
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody UserRequest request) {
        return ResponseEntity.ok(userService.updateProfile(currentUserId(), request));
    }

    @PutMapping("/me/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changePassword(@RequestBody ChangePasswordRequest request) {
        userService.changePassword(currentUserId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/addresses")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<AddressResponse>> listAddresses() {
        return ResponseEntity.ok(userService.listAddresses(currentUserId()));
    }

    @PostMapping("/me/addresses")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AddressResponse> addAddress(@Valid @RequestBody AddressRequest request) {
        AddressResponse response = userService.addAddress(currentUserId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/me/addresses/{addressId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AddressResponse> updateAddress(@PathVariable UUID addressId,
                                                         @Valid @RequestBody AddressRequest request) {
        return ResponseEntity.ok(userService.updateAddress(currentUserId(), addressId, request));
    }

    @DeleteMapping("/me/addresses/{addressId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> deleteAddress(@PathVariable UUID addressId) {
        userService.deleteAddress(currentUserId(), addressId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/me/addresses/{addressId}/default")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> setDefaultAddress(@PathVariable UUID addressId) {
        userService.setDefaultAddress(currentUserId(), addressId);
        return ResponseEntity.noContent().build();
    }

    public record ChangePasswordRequest(String currentPassword, String newPassword) {
    }
}
