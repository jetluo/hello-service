package com.example.hello.common;

public class MessageResponse extends ApiResponse {

    private final String message;

    public MessageResponse(String message) {
        super(currentRequestId());
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
