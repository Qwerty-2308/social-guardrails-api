package com.grid07.social.dto;

import com.grid07.social.enums.AuthorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateCommentRequest(
        @NotNull(message = "authorId is required") Long authorId,
        @NotNull(message = "authorType is required") AuthorType authorType,
        @NotBlank(message = "content cannot be blank") String content,
        Long parentCommentId
) {}
