package io.github.bharathbk77.devmate.exception;

/**
 * Thrown when an upstream AI provider call fails or returns an invalid response. The
 * message is shown to API callers, so it must not contain provider details. The cause is
 * only logged.
 */
public class AiProviderException extends RuntimeException {

	private static final String UNAVAILABLE = "The AI service is unavailable. Please try again.";

	public AiProviderException(Throwable cause) {
		super(UNAVAILABLE, cause);
	}

	public AiProviderException(String message) {
		super(message);
	}

}
