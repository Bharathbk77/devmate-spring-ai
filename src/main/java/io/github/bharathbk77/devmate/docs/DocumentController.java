package io.github.bharathbk77.devmate.docs;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import io.github.bharathbk77.devmate.docs.dto.DocumentInfo;
import io.github.bharathbk77.devmate.docs.dto.DocumentUploadRequest;
import io.github.bharathbk77.devmate.docs.service.DocumentService;
import jakarta.validation.Valid;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * REST controller for indexing documents into the RAG knowledge base.
 */
@RestController
@RequestMapping("/api/docs")
class DocumentController {

	private final DocumentService documentService;

	DocumentController(DocumentService documentService) {
		this.documentService = documentService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	DocumentInfo upload(@Valid @RequestBody DocumentUploadRequest request) {
		return documentService.ingest(request);
	}

	@PostMapping(path = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	DocumentInfo uploadFile(@RequestParam("file") MultipartFile file) throws IOException {
		if (file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file must not be empty");
		}
		String title = file.getOriginalFilename() != null && !file.getOriginalFilename().isBlank()
				? file.getOriginalFilename() : "uploaded-doc";
		String content = new TikaDocumentReader(new ByteArrayResource(file.getBytes())).get()
			.stream()
			.map(doc -> doc.getText())
			.collect(Collectors.joining("\n\n"));
		if (content.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not extract text from uploaded file");
		}
		return documentService.ingest(new DocumentUploadRequest(title, content));
	}

	@GetMapping
	List<DocumentInfo> list() {
		return documentService.list();
	}

	@DeleteMapping("/{title}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable String title) {
		documentService.deleteByTitle(title);
	}

}

