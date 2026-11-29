package com.aditya.ai_knowledge_assistant.exception;

/**
 * Thrown when an external AI dependency (Ollama embedding or generation) fails.
 * Mapped to HTTP 503 by {@link GlobalExceptionHandler}.
 */
public class AiServiceException extends RuntimeException {

    public AiServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
