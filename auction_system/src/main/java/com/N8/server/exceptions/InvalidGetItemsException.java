package com.N8.server.exceptions;

import java.io.Serializable;

public class InvalidGetItemsException extends IllegalArgumentException implements Serializable {
    private static final long serialVersionUID = 1L;

    public InvalidGetItemsException(String message) {
        super(message);
    }
}