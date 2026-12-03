package com.kkudaero.server.domain.seller.dto;

import com.kkudaero.server.domain.seller.entity.Seller;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @Schema(description = "로그인에 쓸 이메일", example = "seller@example.com")
        @NotBlank @Email @Size(max = Seller.EMAIL_MAX_LENGTH) String email,

        @Schema(description = "비밀번호. " + PasswordPolicy.DESCRIPTION)
        @NotBlank
        @Size(min = PasswordPolicy.MIN_LENGTH, max = PasswordPolicy.MAX_LENGTH)
        @Pattern(regexp = PasswordPolicy.PATTERN, message = PasswordPolicy.PATTERN_MESSAGE)
        String password
) {
}
