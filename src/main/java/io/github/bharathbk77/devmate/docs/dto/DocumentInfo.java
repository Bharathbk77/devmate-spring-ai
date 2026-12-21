package io.github.bharathbk77.devmate.docs.dto;

/**
 * Summary returned after indexing a document into the vector store.
 *
 * @param title document title
 * @param chunks number of embedded chunks stored
 */
public record DocumentInfo(String title, int chunks) {
}

