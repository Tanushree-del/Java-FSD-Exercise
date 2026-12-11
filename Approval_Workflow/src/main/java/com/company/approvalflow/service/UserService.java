package com.company.approvalflow.service;

import com.company.approvalflow.dto.CreateUserRequestDto;
import com.company.approvalflow.dto.UserResponseDto;
import com.company.approvalflow.exception.ResourceNotFoundException;
import com.company.approvalflow.model.User;
import com.company.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import com.company.approvalflow.dto.UpdateUserRequestDto;
import com.company.approvalflow.dto.UpdateUserStatusDto;
import com.company.approvalflow.exception.BadRequestException;
import java.time.Instant;


import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponseDto> getAllActiveUsers() {
        return userRepository.findByActiveTrue()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public UserResponseDto getUserById(String id) {
        User user = userRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Active user", "id", id));
        return toDto(user);
    }

    public User getActiveUserEntity(String id) {
        return userRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Active user", "id", id));
    }

    private UserResponseDto toDto(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getActiveRequestCount(),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

        public UserResponseDto createUser(CreateUserRequestDto request) {
        if (userRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new BadRequestException("Email is already registered");
        }

        Instant now = Instant.now();
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setRole(request.role());
        user.setActive(true);
        user.setActiveRequestCount(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setVersion(0);

        return toDto(userRepository.save(user));
    }

    public UserResponseDto updateUser(String id, UpdateUserRequestDto request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        userRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new BadRequestException("Email is already in use");
                });

        user.setName(request.name().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setUpdatedAt(Instant.now());

        return toDto(userRepository.save(user));
    }

    public UserResponseDto updateUserStatus(String id, UpdateUserStatusDto request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        user.setActive(request.active());
        user.setUpdatedAt(Instant.now());

        return toDto(userRepository.save(user));
    }

}
