package com.example.hello.auth;

import com.example.hello.common.ErrorCode;
import com.example.hello.common.MessageResponse;
import com.example.hello.exception.BusinessException;
import com.example.hello.user.LoginUser;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;

    public AuthController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    /** 注入 CsrfToken 以触发 CookieCsrfTokenRepository 写入 XSRF-TOKEN Cookie（SPA 模式）。 */
    @GetMapping("/csrf")
    public MessageResponse csrf(CsrfToken csrfToken) {
        return new MessageResponse("CSRF token ready");
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        } catch (AuthenticationException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid username or password");
        }
        SecurityContextHolder.getContext().setAuthentication(authentication);
        LoginUser user = (LoginUser) authentication.getPrincipal();
        return new LoginResponse(user.getUsername(), user.getDisplayName(), "Login successful");
    }

    @GetMapping("/me")
    public LoginResponse me(Authentication authentication) {
        LoginUser user = (LoginUser) authentication.getPrincipal();
        return new LoginResponse(user.getUsername(), user.getDisplayName(), "Authenticated");
    }

    @PostMapping("/logout")
    public MessageResponse logout(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response,
                SecurityContextHolder.getContext().getAuthentication());
        return new MessageResponse("Logged out");
    }
}
