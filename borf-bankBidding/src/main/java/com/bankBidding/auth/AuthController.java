package com.bankBidding.auth;

import com.bankBidding.common.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record LoginReq(
            @NotBlank(message = "账号不能为空") String username,
            @NotBlank(message = "密码不能为空") String password) {
    }

    public record PasswordReq(
            @NotBlank(message = "原密码不能为空") String oldPassword,
            @NotBlank(message = "新密码不能为空") String newPassword) {
    }

    @Operation(summary = "账号密码登录，返回 JWT")
    @PostMapping("/login")
    public R<LoginVO> login(@Valid @RequestBody LoginReq req) {
        return R.ok(authService.login(req.username(), req.password()));
    }

    @Operation(summary = "修改当前账号密码")
    @PostMapping("/password")
    public R<Void> changePassword(@Valid @RequestBody PasswordReq req) {
        authService.changePassword(UserContext.require(), req.oldPassword(), req.newPassword());
        return R.ok(null);
    }

    @Operation(summary = "当前登录用户信息")
    @GetMapping("/profile")
    public R<LoginVO.UserInfo> profile() {
        return R.ok(authService.profile(UserContext.require()));
    }
}