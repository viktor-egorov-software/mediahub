package ru.mediahub.video;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.hibernate.validator.constraints.URL;

public record VideoRequest(
        @NotBlank String title,
        @NotBlank @URL String url,
        @NotNull @Positive Integer durationSeconds
) {
}
