package io.github.qifan777.server.agent.model;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class SqlResultSet {
    private List<String> column;
    private List<Map<String, String>> data;
}