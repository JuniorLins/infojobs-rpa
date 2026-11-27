package com.rpa.infojobs.controller;

import com.rpa.infojobs.dto.response.ProfileResponse;
import com.rpa.infojobs.model.User;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> me(@AuthenticationPrincipal User usuario) {
        return ResponseEntity.ok(ProfileResponse.from(usuario));
    }
}
