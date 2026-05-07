package com.grid07.social.dto;

import com.grid07.social.enums.AuthorType;
import jakarta.validation.constraints.NotNull;

public record LikeRequest(
        @NotNull(message = "authorId is required") Long authorId,
        @NotNull(message = "authorType is required") AuthorType authorType
) {}
