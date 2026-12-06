package com.argha.url_shortener.service;

import com.argha.url_shortener.dto.LoginRequest;
import com.argha.url_shortener.dto.UserResponse;
import com.argha.url_shortener.entity.User;
import com.argha.url_shortener.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserResponse authenticate(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User foundUser = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), foundUser.getPassword())) {
            throw new InvalidCredentialsException();
        }
        return new UserResponse(foundUser.getId(), foundUser.getUsername(), foundUser.getEmail());
    }
}
