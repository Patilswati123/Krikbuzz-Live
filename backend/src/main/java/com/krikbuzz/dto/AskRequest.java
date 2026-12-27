package com.krikbuzz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(
        @NotBlank(message = "Question is required")
        @Size(max = 500, message = "Question cannot exceed 500 characters")
        String question
) {}
