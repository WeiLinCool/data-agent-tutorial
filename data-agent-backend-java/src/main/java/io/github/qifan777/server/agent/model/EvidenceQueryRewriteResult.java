package io.github.qifan777.server.agent.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.Data;

@Data
public class EvidenceQueryRewriteResult {

    @JsonProperty("standalone_query")
    @JsonPropertyDescription("独立查询语句")
    private String standaloneQuery;
}