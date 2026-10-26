package com.example.homework.notification.exception;

public class CircuitBreakerOpenException extends RuntimeException {

  public CircuitBreakerOpenException(String message) {
    super(message);
  }
}
