package io.github.bharathbk77.devmate.limits;

import java.time.Duration;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Limits the requests that call an AI model, to protect the provider quota. One limit covers
 * everyone, because there is only one user.
 */
@Configuration
class AiRequestLimit implements WebMvcConfigurer, HandlerInterceptor {

	private static final String EVERYONE = "everyone";

	private final RequestCounter counter;

	AiRequestLimit(@Value("${devmate.limits.ai-requests-per-minute}") int requestsPerMinute) {
		this.counter = new RequestCounter(requestsPerMinute, Duration.ofMinutes(1));
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(this)
			.addPathPatterns("/api/chat/**", "/api/docs/**", "/api/tickets/**", "/api/reviews/**", "/api/images/**");
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		// Reading and deleting use no model. A streamed answer passes here a second time as ASYNC.
		if (!"POST".equals(request.getMethod()) || request.getDispatcherType() != DispatcherType.REQUEST
				|| counter.tryAdd(EVERYONE)) {
			return true;
		}
		long seconds = Math.max(1, counter.secondsBlocked(EVERYONE));
		response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
		throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
				"Too many AI requests. Try again in " + seconds + " seconds.");
	}

}
