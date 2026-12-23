package ru.mediahub.comment;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

record CommentRequest(@NotBlank String text, Map<String, Object> metadata) {
}
