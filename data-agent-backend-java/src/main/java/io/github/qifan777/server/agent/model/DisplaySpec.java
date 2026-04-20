package io.github.qifan777.server.agent.model;

import lombok.Data;

import java.util.List;

@Data
public class DisplaySpec {
    private String type;
    private String title;
    private String x;
    private List<String> y;
}