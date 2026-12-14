package com.N8.server.exceptions;

public class InvalidGetItemsException extends IllegalArgumentException {
    public InvalidGetItemsException(String message) {
        super(message);
    }
}