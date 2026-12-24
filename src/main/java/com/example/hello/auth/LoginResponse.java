package com.example.hello.auth;

import com.example.hello.common.ApiResponse;

public class LoginResponse extends ApiResponse {

    private final String username;
    private final String displayName;
    private final String message;

    public LoginResponse(String username, String displayName, String message) {
        super(currentRequestId());
        this.username = username;
        this.displayName = displayName;
        this.message = message;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getMessage() {
        return message;
    }
}
