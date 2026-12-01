package com.reddit.content.exception;

public class SpringRedditException extends RuntimeException {

    public SpringRedditException(String message) {
        super(message);
    }

    public SpringRedditException(String message, Exception cause) {
        super(message, cause);
    }
}
