package io.github.bharathbk77.devmate.security;

import java.io.IOException;
import java.time.Duration;

import io.github.bharathbk77.devmate.limits.RequestCounter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Blocks an address for a while after too many wrong passwords. The correct password is refused
 * during that time too, because otherwise guessing could simply continue.
 */
class LoginLimitFilter extends OncePerRequestFilter {

	private final RequestCounter failures;

	LoginLimitFilter(int maxFailures, Duration window) {
		this.failures = new RequestCounter(maxFailures, window);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		// The first request of a browser has no password yet. That is not a failed login.
		if (request.getHeader(HttpHeaders.AUTHORIZATION) == null) {
			chain.doFilter(request, response);
			return;
		}
		String address = request.getRemoteAddr();
		long seconds = failures.secondsBlocked(address);
		if (seconds > 0) {
			response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
			response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
			response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
			response.getWriter()
				.write("{\"status\":429,\"title\":\"Too Many Requests\",\"detail\":\"Too many wrong passwords. Try again later.\"}");
			return;
		}
		chain.doFilter(request, response);
		if (response.getStatus() == HttpStatus.UNAUTHORIZED.value()) {
			failures.tryAdd(address);
		}
	}

}
