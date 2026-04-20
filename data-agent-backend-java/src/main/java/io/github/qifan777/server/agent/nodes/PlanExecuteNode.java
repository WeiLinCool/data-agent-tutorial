package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.Plan;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class PlanExecuteNode implements NodeAction {

    @Override
    public Map<String, Object> apply(OverAllState state) {
        PlanStep currentStep = Plan.getCurrentStep(state);
        String nextNode = currentStep.getToolToUse();

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Planning.NEXT_NODE, nextNode);
        return result;
    }
}