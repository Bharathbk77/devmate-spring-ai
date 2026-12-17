package io.github.bharathbk77.devmate.exception;

/**
 * Thrown when an upstream AI provider call fails or returns an invalid response.
 */
public class AiProviderException extends RuntimeException {

	public AiProviderException(String message, Throwable cause) {
		super(message, cause);
	}

	public AiProviderException(String message) {
		super(message);
	}

}

