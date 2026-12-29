package io.github.bharathbk77.devmate.security;

import java.time.Duration;
import java.util.Set;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

/**
 * One username and password protect the UI, the API and the MCP server. Spring Boot creates
 * the user from {@code spring.security.user.*} in application.properties.
 */
@Configuration
class SecurityConfig {

	private static final Set<String> READ_ONLY_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http,
			@Value("${devmate.limits.failed-logins}") int maxFailedLogins) throws Exception {
		return http
			.addFilterBefore(new LoginLimitFilter(maxFailedLogins, Duration.ofMinutes(15)),
					BasicAuthenticationFilter.class)
			.authorizeHttpRequests(requests -> requests
				// Spring's internal step that writes an error response. Clients cannot start it.
				.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				// The hosting provider calls the health check without a password
				.requestMatchers("/actuator/health")
				.permitAll()
				.anyRequest()
				.authenticated())
			// The browser shows its own login window and then sends the password with each request
			.httpBasic(Customizer.withDefaults())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			// Those requests would need a token that is never handed out, so they are refused
			.csrf(csrf -> csrf.requireCsrfProtectionMatcher(SecurityConfig::isChangeFromAnotherSite))
			.build();
	}

	/**
	 * The browser also adds the password when another website sends a request to DevMate. Browsers
	 * state the origin in Sec-Fetch-Site. Tools such as curl do not send this header.
	 */
	private static boolean isChangeFromAnotherSite(HttpServletRequest request) {
		String site = request.getHeader("Sec-Fetch-Site");
		return !READ_ONLY_METHODS.contains(request.getMethod()) && site != null && !site.equals("same-origin")
				&& !site.equals("none");
	}

}
