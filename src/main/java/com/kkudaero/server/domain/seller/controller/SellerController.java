package com.kkudaero.server.domain.seller.controller;

import com.kkudaero.server.domain.seller.dto.KakaoLoginRequest;
import com.kkudaero.server.domain.seller.dto.LoginRequest;
import com.kkudaero.server.domain.seller.dto.PasswordChangeRequest;
import com.kkudaero.server.domain.seller.dto.RefreshTokenRequest;
import com.kkudaero.server.domain.seller.dto.SellerBusinessRequest;
import com.kkudaero.server.domain.seller.dto.SellerProfileRequest;
import com.kkudaero.server.domain.seller.dto.SellerResponse;
import com.kkudaero.server.domain.seller.dto.SignUpRequest;
import com.kkudaero.server.domain.seller.dto.TokenResponse;
import com.kkudaero.server.domain.seller.dto.WithdrawalRequest;
import com.kkudaero.server.domain.seller.service.SellerKakaoService;
import com.kkudaero.server.domain.seller.service.SellerService;
import com.kkudaero.server.domain.seller.service.SellerTokenService;
import com.kkudaero.server.global.response.ApiResponse;
import com.kkudaero.server.global.security.SellerPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sellers")
@RequiredArgsConstructor
@Tag(name = "Seller", description = "셀러 가입·로그인·내 정보·사업자 정보")
public class SellerController {

    private final SellerService sellerService;
    private final SellerTokenService sellerTokenService;
    private final SellerKakaoService sellerKakaoService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "셀러 가입", description = "이메일과 비밀번호로 가입합니다. 이미 가입한 이메일이면 409를 돌려줍니다.")
    public ApiResponse<SellerResponse> createSeller(@Valid @RequestBody SignUpRequest request) {
        return ApiResponse.success(sellerService.createSeller(request));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(
            summary = "로그인",
            description = "이메일과 비밀번호가 맞으면 액세스 토큰과 리프레시 토큰을 돌려줍니다. "
                    + "같은 이메일로 계속 실패하면 한동안 맞는 비밀번호로도 로그인할 수 없고 429를 돌려줍니다."
    )
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(sellerService.login(request));
    }

    @PostMapping("/login/kakao")
    @SecurityRequirements
    @Operation(
            summary = "카카오 로그인",
            description = "카카오 인가 코드로 로그인하고 액세스 토큰과 리프레시 토큰을 돌려줍니다. 처음이면 가입시킵니다. "
                    + "카카오가 준 이메일로 이미 가입한 계정이 있으면 합치지 않고 409를 돌려줍니다. "
                    + "인가 코드가 틀렸거나 이미 썼으면 401, 카카오와 통신하지 못하면 503을 돌려줍니다."
    )
    public ApiResponse<TokenResponse> loginWithKakao(@Valid @RequestBody KakaoLoginRequest request) {
        return ApiResponse.success(sellerKakaoService.login(request));
    }

    @PostMapping("/token")
    @SecurityRequirements
    @Operation(
            summary = "토큰 재발급",
            description = "리프레시 토큰으로 새 액세스 토큰과 새 리프레시 토큰을 받습니다. 쓴 리프레시 토큰은 다시 쓸 수 없고, "
                    + "이미 쓴 토큰을 다시 보내면 그 셀러의 리프레시 토큰이 모두 무효가 됩니다. "
                    + "다만 방금 쓴 토큰은 동시에 온 요청으로 보고 새 토큰을 줍니다. "
                    + "토큰이 없거나 만료됐으면 401을 돌려줍니다. Authorization 헤더 없이 보냅니다."
    )
    public ApiResponse<TokenResponse> updateTokens(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.success(sellerTokenService.updateTokens(request.refreshToken()));
    }

    @PostMapping("/logout")
    @SecurityRequirements
    @Operation(
            summary = "로그아웃",
            description = "리프레시 토큰을 무효로 만듭니다. 이미 무효인 토큰을 보내도 성공합니다. "
                    + "이미 받은 액세스 토큰은 만료될 때까지 쓸 수 있으니 클라이언트에서 지웁니다. Authorization 헤더 없이 보냅니다."
    )
    public ApiResponse<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        sellerTokenService.deleteToken(request.refreshToken());
        return ApiResponse.success();
    }

    @GetMapping("/me")
    @Operation(
            summary = "내 정보 조회",
            description = "액세스 토큰의 주인인 셀러의 이메일, 로그인 수단, 이름, 사업자 정보를 돌려줍니다. "
                    + "입력하지 않은 항목은 null입니다."
    )
    public ApiResponse<SellerResponse> getMe(@AuthenticationPrincipal SellerPrincipal principal) {
        return ApiResponse.success(sellerService.getSeller(principal.sellerId()));
    }

    @PatchMapping("/me/profile")
    @Operation(summary = "프로필 수정", description = "화면에 보여 줄 이름을 바꿉니다. 비워서 보내면 이름을 지웁니다.")
    public ApiResponse<SellerResponse> updateProfile(
            @AuthenticationPrincipal SellerPrincipal principal,
            @Valid @RequestBody SellerProfileRequest request
    ) {
        return ApiResponse.success(sellerService.updateProfile(principal.sellerId(), request));
    }

    @PutMapping("/me/business")
    @Operation(
            summary = "사업자 정보 수정",
            description = "상호, 사업자등록번호, 통신판매업 신고번호, 전자상거래업자부호를 한꺼번에 바꿉니다. "
                    + "비우거나 뺀 항목은 지워집니다. 사업자등록번호는 형식만 확인하고 실제 등록 여부는 확인하지 않습니다."
    )
    public ApiResponse<SellerResponse> updateBusiness(
            @AuthenticationPrincipal SellerPrincipal principal,
            @Valid @RequestBody SellerBusinessRequest request
    ) {
        return ApiResponse.success(sellerService.updateBusiness(principal.sellerId(), request));
    }

    @PatchMapping("/me/password")
    @Operation(
            summary = "비밀번호 변경",
            description = "현재 비밀번호를 확인한 뒤 새 비밀번호로 바꿉니다. 바꾸면 이전 리프레시 토큰이 모두 무효가 되고, "
                    + "응답으로 받은 새 토큰 한 쌍을 저장해 이어서 씁니다. 다른 기기는 액세스 토큰이 만료되면 다시 로그인해야 합니다. "
                    + "현재 비밀번호가 틀리면 403, 새 비밀번호가 현재와 같으면 400을 돌려줍니다. "
                    + "카카오로 가입한 계정은 비밀번호가 없어 400을 돌려줍니다."
    )
    public ApiResponse<TokenResponse> updatePassword(
            @AuthenticationPrincipal SellerPrincipal principal,
            @Valid @RequestBody PasswordChangeRequest request
    ) {
        return ApiResponse.success(sellerService.updatePassword(principal.sellerId(), request));
    }

    @PostMapping("/me/withdrawal")
    @Operation(
            summary = "탈퇴",
            description = "비밀번호를 확인한 뒤 계정과 주문, 알림, 알림 설정, 체크리스트 기록을 모두 지웁니다. "
                    + "되돌릴 수 없고, 이미 받은 토큰은 더 쓸 수 없습니다. 비밀번호가 틀리면 403을 돌려줍니다. "
                    + "카카오로 가입한 계정은 비밀번호 없이 탈퇴하고 카카오 연결도 끊습니다."
    )
    public ApiResponse<Void> deleteSeller(
            @AuthenticationPrincipal SellerPrincipal principal,
            @Valid @RequestBody WithdrawalRequest request
    ) {
        sellerService.deleteSeller(principal.sellerId(), request.password());
        return ApiResponse.success();
    }
}
