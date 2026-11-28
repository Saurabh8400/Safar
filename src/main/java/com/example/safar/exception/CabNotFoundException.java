package com.example.safar.exception;

public class CabNotFoundException extends RuntimeException {

    public CabNotFoundException(String message) {
        super(message);
    }
}
