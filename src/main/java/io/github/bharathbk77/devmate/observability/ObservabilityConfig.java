package io.github.bharathbk77.devmate.observability;

import io.micrometer.observation.ObservationFilter;
import org.springframework.ai.vectorstore.observation.VectorStoreObservationDocumentation.HighCardinalityKeyNames;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ObservabilityConfig {

	/**
	 * Spring AI leaves the text of questions and answers out of the traces, except in the document
	 * search, where the question is the search text. Questions can be private, so it is removed.
	 */
	@Bean
	ObservationFilter removeSearchText() {
		return step -> step.removeHighCardinalityKeyValue(HighCardinalityKeyNames.DB_VECTOR_QUERY_CONTENT.asString());
	}

}
