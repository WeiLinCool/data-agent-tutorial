package io.github.qifan777.server.agent.edges;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class PlanExecutorEdge implements EdgeAction {

    @Override
    public String apply(OverAllState state) {
        String nextNode = state.value(DataAgentSpec.Graph.StateKey.Planning.NEXT_NODE, "").orElse("");
        int currentStep = state.value(DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, 1).orElse(1);
        Plan plan = Plan.getPlan(state);

        if (currentStep > plan.getExecutionPlan().size()) {
            log.info("[PlanExecutorEdge]所有步骤执行完成，返回END节点");
            return StateGraph.END;
        }

        log.info("[PlanExecutorEdge]下一步执行节点: {}", nextNode);

        switch (nextNode) {
            case DataAgentSpec.Graph.Node.SQL_GENERATION:
                return DataAgentSpec.Graph.Node.SQL_GENERATION;
            case DataAgentSpec.Graph.Node.PYTHON_GENERATION:
                return DataAgentSpec.Graph.Node.PYTHON_GENERATION;
            case DataAgentSpec.Graph.Node.REPORT_GENERATION:
                return DataAgentSpec.Graph.Node.REPORT_GENERATION;
            default:
                log.warn("[PlanExecutorEdge]未知的节点类型: {}, 返回END", nextNode);
                return StateGraph.END;
        }
    }
}