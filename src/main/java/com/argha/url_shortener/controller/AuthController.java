package com.argha.url_shortener.controller;

import com.argha.url_shortener.dto.LoginRequest;
import com.argha.url_shortener.dto.SignupRequest;
import com.argha.url_shortener.dto.UserResponse;
import com.argha.url_shortener.service.AuthService;
import com.argha.url_shortener.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/signup")
    public ResponseEntity<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        UserResponse newUser = authService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(newUser);
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
        UserResponse foundUser = userService.authenticate(request);
        return ResponseEntity.ok(foundUser);
    }
}
