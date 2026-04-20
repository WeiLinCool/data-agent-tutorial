package io.github.qifan777.server.agent.edges;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class HumanFeedbackEdge implements EdgeAction {

    @Override
    public String apply(OverAllState state) {
        Object approved = state.value(DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_APPROVED)
                .orElse(null);
        String feedback = state.value(DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_FEEDBACK, "")
                .orElse("");

        if (approved != null && Boolean.TRUE.equals(approved)) {
            log.info("[HumanFeedbackEdge]用户确认通过，进入PlanExecuteNode节点");
            return DataAgentSpec.Graph.Node.PLAN_EXECUTION;
        } else if (!feedback.isEmpty()) {
            log.info("[HumanFeedbackEdge]用户提供了反馈，返回PlannerNode节点进行修正");
            return DataAgentSpec.Graph.Node.PLANNER;
        } else {
            log.info("[HumanFeedbackEdge]用户拒绝且无反馈，返回END节点");
            return StateGraph.END;
        }
    }
}