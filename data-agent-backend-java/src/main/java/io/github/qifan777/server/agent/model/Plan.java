package io.github.qifan777.server.agent.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.Data;

import java.util.List;

@Data
public class Plan {

    @JsonProperty("thought_process")
    @JsonPropertyDescription("简要描述你的分析思路。必须明确提到你检查了哪些表和字段")
    private String thoughtProcess;

    @JsonProperty("execution_plan")
    @JsonPropertyDescription("执行计划的步骤列表")
    private List<PlanStep> executionPlan;

    public static Plan getPlan(com.alibaba.cloud.ai.graph.OverAllState state) {
        String planStr = state.value(io.github.qifan777.server.agent.DataAgentSpec.Graph.StateKey.Planning.PLAN, "")
                .orElse("");
        if (planStr.isEmpty()) {
            throw new RuntimeException("plan json反序列化失败");
        }
        return io.github.qifan777.server.shared.json.JsonUtil.fromJson(planStr, Plan.class);
    }

    public static PlanStep getCurrentStep(com.alibaba.cloud.ai.graph.OverAllState state) {
        Plan plan = getPlan(state);
        int step = state.value(io.github.qifan777.server.agent.DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, 1)
                .orElse(1);
        return plan.getExecutionPlan().get(step - 1);
    }
}