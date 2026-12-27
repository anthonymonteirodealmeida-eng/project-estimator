package com.anthony.engsoft.estimator.user;

import java.time.Instant;
import java.util.UUID;

public record CreatedUserResponse(UUID id, String username, Instant createdAt) {

    public static CreatedUserResponse from(AppUser user) {
        return new CreatedUserResponse(user.getId(), user.getUsername(), user.getCreatedAt());
    }
}
