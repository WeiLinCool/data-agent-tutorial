package io.github.qifan777.server.agent.config;

import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.serializer.StateSerializer;
import com.alibaba.cloud.ai.graph.serializer.plain_text.jackson.SpringAIJacksonStateSerializer;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.edges.FeasibilityAssessmentEdge;
import io.github.qifan777.server.agent.edges.HumanFeedbackEdge;
import io.github.qifan777.server.agent.edges.PlanExecutorEdge;
import io.github.qifan777.server.agent.nodes.*;
import io.github.qifan777.server.graph.nodes.SqlExecuteNode;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class GraphConfiguration {

    @Bean
    public SpringAIJacksonStateSerializer serializer() {
        SpringAIJacksonStateSerializer serializer = new SpringAIJacksonStateSerializer(OverAllState::new);
        serializer.getObjectMapper().registerModule(new JavaTimeModule());
        return serializer;
    }

    @Bean
    public StateGraph graph(
            EvidenceRecallNode evidenceRecallNode,
            SchemeReCallNode schemeReCallNode,
            TableRelationNode tableRelationNode,
            FeasibilityAssessmentNode feasibilityAssessmentNode,
            PlannerNode plannerNode,
            StateSerializer serializer,
            HumanFeedbackNode humanFeedbackNode,
            PlanExecuteNode planExecuteNode,
            SqlGeneratorNode sqlGeneratorNode,
            SqlExecuteNode sqlExecuteNode,
            PythonGeneratorNode pythonGeneratorNode,
            PythonExecuteNode pythonExecuteNode,
            PythonAnalyzeNode pythonAnalyzeNode,
            ReportGeneratorNode reportGeneratorNode
    ) {
        KeyStrategyFactory keyStrategyFactory = new KeyStrategyFactory(() -> {
            Map<String, KeyStrategy> map = new HashMap<>();

            map.put(DataAgentSpec.Graph.StateKey.Input.USER_INPUT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Input.DATABASE_ID, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Input.MULTI_TURN_CONTEXT, new ReplaceStrategy());

            map.put(DataAgentSpec.Graph.StateKey.Recall.REWRITE_QUERY, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Recall.EVIDENCE, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Recall.TABLE_SCHEMA, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Recall.COLUMN_SCHEMA, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Recall.TABLE_RELATION, new ReplaceStrategy());

            map.put(DataAgentSpec.Graph.StateKey.Planning.PLAN, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Planning.REPAIR_COUNT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Planning.NEXT_NODE, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Planning.EXECUTION_OUTPUT, new ReplaceStrategy());

            map.put(DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_APPROVED, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_FEEDBACK, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.HumanReview.NEXT_NODE, new ReplaceStrategy());

            map.put(DataAgentSpec.Graph.StateKey.Execution.FEASIBILITY_RESULT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Execution.SQL_GENERATION_RESULT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Execution.SQL_EXECUTION_RESULT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Execution.PYTHON_GENERATION_RESULT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Execution.PYTHON_EXECUTION_RESULT, new ReplaceStrategy());
            map.put(DataAgentSpec.Graph.StateKey.Execution.REPORT_RESULT, new ReplaceStrategy());

            return map;
        });

        Map<String, String> feasibilityBranchMap = new HashMap<>();
        feasibilityBranchMap.put(DataAgentSpec.Graph.Node.PLANNER, DataAgentSpec.Graph.Node.PLANNER);
        feasibilityBranchMap.put(StateGraph.END, StateGraph.END);

        Map<String, String> humanFeedbackBranchMap = new HashMap<>();
        humanFeedbackBranchMap.put(StateGraph.END, StateGraph.END);
        humanFeedbackBranchMap.put(DataAgentSpec.Graph.Node.PLAN_EXECUTION, DataAgentSpec.Graph.Node.PLAN_EXECUTION);
        humanFeedbackBranchMap.put(DataAgentSpec.Graph.Node.PLANNER, DataAgentSpec.Graph.Node.PLANNER);

        Map<String, String> planExecutorBranchMap = new HashMap<>();
        planExecutorBranchMap.put(DataAgentSpec.Graph.Node.SQL_GENERATION, DataAgentSpec.Graph.Node.SQL_GENERATION);
        planExecutorBranchMap.put(DataAgentSpec.Graph.Node.PYTHON_GENERATION, DataAgentSpec.Graph.Node.PYTHON_GENERATION);
        planExecutorBranchMap.put(DataAgentSpec.Graph.Node.REPORT_GENERATION, DataAgentSpec.Graph.Node.REPORT_GENERATION);
        planExecutorBranchMap.put(StateGraph.END, StateGraph.END);

        return new StateGraph(DataAgentSpec.GRAPH_NAME, keyStrategyFactory, serializer)
                .addNode(DataAgentSpec.Graph.Node.EVIDENCE_RECALL, AsyncNodeAction.nodeAsync(evidenceRecallNode))
                .addNode(DataAgentSpec.Graph.Node.SCHEMA_RECALL, AsyncNodeAction.nodeAsync(schemeReCallNode))
                .addNode(DataAgentSpec.Graph.Node.TABLE_RELATION, AsyncNodeAction.nodeAsync(tableRelationNode))
                .addNode(DataAgentSpec.Graph.Node.FEASIBILITY_ASSESSMENT, AsyncNodeAction.nodeAsync(feasibilityAssessmentNode))
                .addNode(DataAgentSpec.Graph.Node.PLANNER, AsyncNodeAction.nodeAsync(plannerNode))
                .addNode(DataAgentSpec.Graph.Node.HUMAN_FEEDBACK, AsyncNodeAction.nodeAsync(humanFeedbackNode))
                .addNode(DataAgentSpec.Graph.Node.PLAN_EXECUTION, AsyncNodeAction.nodeAsync(planExecuteNode))
                .addNode(DataAgentSpec.Graph.Node.SQL_GENERATION, AsyncNodeAction.nodeAsync(sqlGeneratorNode))
                .addNode(DataAgentSpec.Graph.Node.SQL_EXECUTION, AsyncNodeAction.nodeAsync(sqlExecuteNode))
                .addNode(DataAgentSpec.Graph.Node.PYTHON_GENERATION, AsyncNodeAction.nodeAsync(pythonGeneratorNode))
                .addNode(DataAgentSpec.Graph.Node.PYTHON_EXECUTION, AsyncNodeAction.nodeAsync(pythonExecuteNode))
                .addNode(DataAgentSpec.Graph.Node.PYTHON_ANALYSIS, AsyncNodeAction.nodeAsync(pythonAnalyzeNode))
                .addNode(DataAgentSpec.Graph.Node.REPORT_GENERATION, AsyncNodeAction.nodeAsync(reportGeneratorNode))
                .addEdge(StateGraph.START, DataAgentSpec.Graph.Node.EVIDENCE_RECALL)
                .addEdge(DataAgentSpec.Graph.Node.EVIDENCE_RECALL, DataAgentSpec.Graph.Node.SCHEMA_RECALL)
                .addEdge(DataAgentSpec.Graph.Node.SCHEMA_RECALL, DataAgentSpec.Graph.Node.TABLE_RELATION)
                .addEdge(DataAgentSpec.Graph.Node.TABLE_RELATION, DataAgentSpec.Graph.Node.FEASIBILITY_ASSESSMENT)
                .addConditionalEdges(
                        DataAgentSpec.Graph.Node.FEASIBILITY_ASSESSMENT,
                        AsyncEdgeAction.edgeAsync(new FeasibilityAssessmentEdge()),
                        feasibilityBranchMap
                )
                .addEdge(DataAgentSpec.Graph.Node.PLANNER, DataAgentSpec.Graph.Node.HUMAN_FEEDBACK)
                .addConditionalEdges(
                        DataAgentSpec.Graph.Node.HUMAN_FEEDBACK,
                        AsyncEdgeAction.edgeAsync(new HumanFeedbackEdge()),
                        humanFeedbackBranchMap
                )
                .addConditionalEdges(
                        DataAgentSpec.Graph.Node.PLAN_EXECUTION,
                        AsyncEdgeAction.edgeAsync(new PlanExecutorEdge()),
                        planExecutorBranchMap
                )
                .addEdge(DataAgentSpec.Graph.Node.SQL_GENERATION, DataAgentSpec.Graph.Node.SQL_EXECUTION)
                .addEdge(DataAgentSpec.Graph.Node.SQL_EXECUTION, DataAgentSpec.Graph.Node.PLAN_EXECUTION)
                .addEdge(DataAgentSpec.Graph.Node.PYTHON_GENERATION, DataAgentSpec.Graph.Node.PYTHON_EXECUTION)
                .addEdge(DataAgentSpec.Graph.Node.PYTHON_EXECUTION, DataAgentSpec.Graph.Node.PYTHON_ANALYSIS)
                .addEdge(DataAgentSpec.Graph.Node.PYTHON_ANALYSIS, DataAgentSpec.Graph.Node.PLAN_EXECUTION)
                .addEdge(DataAgentSpec.Graph.Node.REPORT_GENERATION, StateGraph.END);
    }
}