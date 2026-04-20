package io.github.qifan777.server.agent.edges;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class FeasibilityAssessmentEdge implements EdgeAction {

    @Override
    public String apply(OverAllState state) {
        String output = state.value(DataAgentSpec.Graph.StateKey.Execution.FEASIBILITY_RESULT, "").orElse("");
        
        if (output.contains("【需求类型】：《数据分析》")) {
            log.info("[FeasibilityAssessmentNodeEdge]需求类型为数据分析，进入PlannerNode节点");
            return DataAgentSpec.Graph.Node.PLANNER;
        } else {
            log.info("[FeasibilityAssessmentNodeEdge]需求类型非数据分析，返回END节点");
            return StateGraph.END;
        }
    }
}