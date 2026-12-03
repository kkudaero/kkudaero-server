package com.kkudaero.server.domain.seller.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @Schema(description = "본인 확인용 현재 비밀번호")
        @NotBlank String currentPassword,

        @Schema(description = "새 비밀번호. " + PasswordPolicy.DESCRIPTION + ". 현재 비밀번호와 달라야 합니다.")
        @NotBlank
        @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH)
        @Pattern(regexp = PasswordPolicy.PATTERN, message = PasswordPolicy.PATTERN_MESSAGE)
        String newPassword
) {
}
