package com.krikbuzz.dto;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import java.time.Instant;

public record UserDto(
        Long id,
        String email,
        String name,
        Role role,
        Instant createdAt
) {
    public static UserDto from(User user) {
        return new UserDto(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
