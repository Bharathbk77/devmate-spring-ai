package io.github.bharathbk77.devmate.docs.service;

import java.util.List;
import java.util.Map;

import io.github.bharathbk77.devmate.docs.dto.DocumentInfo;
import io.github.bharathbk77.devmate.docs.dto.DocumentUploadRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Default {@link DocumentService} backed by Spring AI's {@link VectorStore}.
 */
@Service
public class DocumentServiceImpl implements DocumentService {

	private static final Logger log = LoggerFactory.getLogger(DocumentServiceImpl.class);

	private final VectorStore vectorStore;

	private final JdbcTemplate jdbcTemplate;

	private final TokenTextSplitter splitter = new TokenTextSplitter();

	public DocumentServiceImpl(VectorStore vectorStore, ObjectProvider<JdbcTemplate> jdbcTemplate) {
		this.vectorStore = vectorStore;
		this.jdbcTemplate = jdbcTemplate.getIfAvailable();
	}

	@Override
	public DocumentInfo ingest(DocumentUploadRequest request) {
		Document doc = new Document(request.content(), Map.of("source", request.title()));
		List<Document> chunks = splitter.apply(List.of(doc));
		vectorStore.add(chunks);
		return new DocumentInfo(request.title(), chunks.size());
	}

	@Override
	public List<Document> search(String query, int topK) {
		try {
			List<Document> results = vectorStore
				.similaritySearch(SearchRequest.builder().query(query).topK(topK).similarityThreshold(0.5).build());
			return results != null ? results : List.of();
		}
		catch (RuntimeException ex) {
			log.warn("Vector search failed, continuing without RAG context: {}", ex.getMessage());
			return List.of();
		}
	}

	@Override
	public List<DocumentInfo> list() {
		if (jdbcTemplate == null) {
			return List.of();
		}
		try {
			return jdbcTemplate.query(
					"SELECT metadata->>'source' AS title, COUNT(*) AS chunks FROM vector_store "
							+ "WHERE metadata->>'source' IS NOT NULL GROUP BY metadata->>'source' ORDER BY title",
					(rs, rowNum) -> new DocumentInfo(rs.getString("title"), rs.getInt("chunks")));
		}
		catch (RuntimeException ex) {
			log.warn("Could not list vector_store documents: {}", ex.getMessage());
			return List.of();
		}
	}

	@Override
	public void deleteByTitle(String title) {
		vectorStore.delete(new FilterExpressionBuilder().eq("source", title).build());
	}

}

