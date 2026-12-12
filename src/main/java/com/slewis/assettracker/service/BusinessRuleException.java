package com.slewis.assettracker.service;

/** Thrown when a request breaks one of the department's rules. The message is shown to the user as-is. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
