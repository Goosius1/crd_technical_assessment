package com.assessment.rebalancer.service;

/** Thrown when a rebalance request fails validation. */
public class InvalidAccountException extends RuntimeException {

    public InvalidAccountException(String message) {
        super(message);
    }
}
