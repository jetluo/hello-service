package com.example.hello.user;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collections;

/** 携带展示名的 Spring Security 用户主体，避免登录成功后二次查库。 */
public class LoginUser extends User {

    private static final long serialVersionUID = 1L;

    private final String displayName;

    public LoginUser(UserEntity entity) {
        super(entity.getUsername(), entity.getPasswordHash(), entity.isEnabled(),
                true, true, true,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        this.displayName = entity.getDisplayName();
    }

    public String getDisplayName() {
        return displayName;
    }
}
