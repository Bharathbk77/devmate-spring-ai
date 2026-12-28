package io.github.bharathbk77.devmate.review.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** Reply of a reviewer agent. */
public record Findings(@JsonPropertyDescription("Real problems only, empty if there are none") List<Finding> findings) {
}
