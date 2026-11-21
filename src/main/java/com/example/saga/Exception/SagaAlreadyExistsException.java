package com.example.saga.Exception;

public class SagaAlreadyExistsException extends RuntimeException {
    public SagaAlreadyExistsException(String message) {
        super(message);
    }
}
