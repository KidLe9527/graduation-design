package com.graduation.collector.core;

public class CollectionFailure extends Exception {
    private final FailureCode code;

    public CollectionFailure(FailureCode code, String message) {
        super(message);
        this.code = code;
    }

    public CollectionFailure(FailureCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public FailureCode code() {
        return code;
    }
}
