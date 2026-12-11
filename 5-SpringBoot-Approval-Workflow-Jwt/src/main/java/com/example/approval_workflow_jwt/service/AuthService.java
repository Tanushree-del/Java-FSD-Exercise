package com.example.approval_workflow_jwt.service;

import com.example.approval_workflow_jwt.dto.auth.LoginRequestDto;
import com.example.approval_workflow_jwt.dto.auth.RegisterRequestDto;
import com.example.approval_workflow_jwt.exception.BadRequestException;
import com.example.approval_workflow_jwt.model.User;
import com.example.approval_workflow_jwt.model.enums.Role;
import com.example.approval_workflow_jwt.repository.UserRepository;
import com.example.approval_workflow_jwt.security.UserPrincipal;
import java.time.Instant;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    /** Self-registration always creates an active USER. Clients cannot choose the role. */
    public User register(RegisterRequestDto dto) {
        if (users.existsByEmailIgnoreCase(dto.email())) {
            throw new BadRequestException("Email is already registered");
        }
        Instant now = Instant.now();
        User user = new User();
        user.setName(dto.name().trim());
        user.setEmail(dto.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(dto.password()));
        user.setRole(Role.USER);
        user.setActive(true);
        user.setActiveRequestCount(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return users.save(user);
    }

    /**
     * Checks email + password with Spring Security (BCrypt) and records lastLoginAt.
     * Throws BadCredentialsException / DisabledException, mapped to 401 by GlobalExceptionHandler.
     */
    public UserPrincipal login(LoginRequestDto dto) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.email().trim(), dto.password()));
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();

        User user = principal.getUser();
        user.setLastLoginAt(Instant.now());
        users.save(user);
        return principal;
    }
}
