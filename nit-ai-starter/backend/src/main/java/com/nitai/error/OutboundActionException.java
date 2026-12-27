package com.nitai.error;

import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

public class OutboundActionException extends ResponseStatusException {

    private final Long actionId;
    private final String actionState;
    private final String problemCode;

    public OutboundActionException(
            HttpStatusCode status, String problemCode, String detail, Long actionId, String actionState) {
        super(status, detail);
        this.problemCode = problemCode;
        this.actionId = actionId;
        this.actionState = actionState;
    }

    public Long getActionId() {
        return actionId;
    }

    public String getActionState() {
        return actionState;
    }

    public String getProblemCode() {
        return problemCode;
    }
}
