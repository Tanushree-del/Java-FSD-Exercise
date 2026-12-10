package com.company.approvalflow.service;

import com.company.approvalflow.dto.UserResponseDto;
import com.company.approvalflow.exception.ResourceNotFoundException;
import com.company.approvalflow.model.User;
import com.company.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;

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
}
