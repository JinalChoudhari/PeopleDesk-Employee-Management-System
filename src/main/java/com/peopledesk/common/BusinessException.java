package com.peopledesk.common;

/** A rule was broken (e.g. "overlapping leave"). The message is safe to show to the user. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
