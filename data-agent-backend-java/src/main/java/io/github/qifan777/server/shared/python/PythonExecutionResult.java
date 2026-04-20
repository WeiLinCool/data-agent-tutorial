package io.github.qifan777.server.shared.python;

import lombok.Data;

@Data
public class PythonExecutionResult {
    private final boolean success;
    private final String output;
    private final String error;

    public PythonExecutionResult(boolean success, String output, String error) {
        this.success = success;
        this.output = output;
        this.error = error;
    }
}