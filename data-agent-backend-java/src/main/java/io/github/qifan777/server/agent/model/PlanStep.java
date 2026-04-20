package io.github.qifan777.server.agent.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.Data;

@Data
public class PlanStep {

    @JsonProperty("step")
    @JsonPropertyDescription("步骤顺序号")
    private Integer step = 0;

    @JsonProperty("tool_to_use")
    @JsonPropertyDescription("工具名称")
    private String toolToUse;

    @JsonProperty("tool_parameters")
    @JsonPropertyDescription("工具参数")
    private ToolParameters toolParameters;

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ToolParameters {

        @JsonProperty("instruction")
        @JsonPropertyDescription("当工具名称tool_to_use是DataAgentSpec.Graph.Node.SQL_GENERATION时这里的值为 当前步骤要做的详细的 SQL 需求，是DataAgentSpec.Graph.Node.PYTHON_GENERATION时填当前步骤要做的详细的编程需求")
        private String instruction;

        @JsonProperty("summary_and_recommendations")
        @JsonPropertyDescription("DataAgentSpec.Graph.Node.REPORT_GENERATION节点专用,仅 REPORT 节点需要此字段，报告的大纲")
        private String summaryAndRecommendations;

        @JsonProperty("sql_query")
        @JsonPropertyDescription("DataAgentSpec.Graph.Node.SQL_GENERATION 运行完后，会把生成的 SQL 塞进来")
        private String sqlQuery;
    }
}