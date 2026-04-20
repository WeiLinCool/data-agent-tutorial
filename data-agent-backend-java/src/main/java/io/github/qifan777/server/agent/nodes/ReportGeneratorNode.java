package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.Plan;
import io.github.qifan777.server.agent.prompt.PromptManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class ReportGeneratorNode implements NodeAction {

    private static final String CLEAN_JSON_EXAMPLE = """
            {
                "title": { "text": "月度销售额" },
                "tooltip": { "trigger": "axis" },
                "xAxis": { "type": "category", "data": ["1月", "2月"] },
                "yAxis": { "type": "value" },
                "series": [
                    { "type": "bar", "data": [120, 200] }
                ]
            }
            """;

    private final ChatModel chatModel;
    private final PromptManager promptManager;

    public ReportGeneratorNode(ChatModel chatModel, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        log.info("apply ReportGeneratorNode");

        String rewriteQuery = state.value(DataAgentSpec.Graph.StateKey.Recall.REWRITE_QUERY, "").orElse("");
        Plan plan = Plan.getPlan(state);
        Map<String, String> result = state.value(
                DataAgentSpec.Graph.StateKey.Planning.EXECUTION_OUTPUT,
                Map.class
        ).orElseThrow(() -> new RuntimeException("Execution output not found"));
        String summaryAndRecommendations = Plan.getCurrentStep(state)
                .getToolParameters()
                .getSummaryAndRecommendations();

        if (summaryAndRecommendations == null) {
            throw new RuntimeException("summaryAndRecommendations is null");
        }

        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put(DataAgentSpec.Graph.StateKey.Execution.REPORT_RESULT,
                generateReport(rewriteQuery, plan, result, summaryAndRecommendations));
        return resultMap;
    }

    private Flux<ChatResponse> generateReport(
            String userInput,
            Plan plan,
            Map<String, String> executionResults,
            String summaryAndRecommendations
    ) {
        String userRequirementsAndPlan = buildUserRequirementsAndPlan(userInput, plan);
        String analysisStepsAndData = buildAnalysisStepsAndData(plan, executionResults);

        String reportPrompt = promptManager.getReportGeneratorPlainPromptTemplate().render(Map.of(
                "user_requirements_and_plan", userRequirementsAndPlan,
                "analysis_steps_and_data", analysisStepsAndData,
                "summary_and_recommendations", summaryAndRecommendations,
                "json_example", CLEAN_JSON_EXAMPLE,
                "optimization_section", ""
        ));

        log.info("Report Node Prompt: \n{}\n", reportPrompt);

        return ChatClient.create(chatModel)
                .prompt()
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .user(reportPrompt)
                .stream()
                .chatResponse();
    }

    private String buildUserRequirementsAndPlan(String userInput, Plan plan) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 用户原始需求\n");
        sb.append(userInput).append("\n\n");

        sb.append("## 执行计划概述\n");
        sb.append("**思考过程**: ").append(plan.getThoughtProcess()).append("\n\n");

        sb.append("## 详细执行步骤\n");
        int index = 0;
        for (PlanStep step : plan.getExecutionPlan()) {
            sb.append("### 步骤 ").append(++index).append(": 步骤编号 ").append(step.getStep()).append("\n");
            sb.append("**工具**: ").append(step.getToolToUse()).append("\n");
            if (step.getToolParameters() != null) {
                sb.append("**参数描述**: ").append(step.getToolParameters().getInstruction()).append("\n");
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    private String buildAnalysisStepsAndData(Plan plan, Map<String, String> executionResults) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 数据执行结果\n");

        if (executionResults.isEmpty()) {
            sb.append("暂无执行结果数据\n");
        } else {
            java.util.List<PlanStep> executionPlan = plan.getExecutionPlan();
            if (executionPlan == null) {
                executionPlan = java.util.List.of();
            }

            for (Map.Entry<String, String> entry : executionResults.entrySet()) {
                String stepKey = entry.getKey();
                if (stepKey.endsWith("_analysis")) {
                    continue;
                }

                sb.append("### ").append(stepKey).append("\n");

                try {
                    int stepIndex = Integer.parseInt(stepKey.replace("step_", "")) - 1;
                    if (stepIndex >= 0 && stepIndex < executionPlan.size()) {
                        PlanStep step = executionPlan.get(stepIndex);
                        sb.append("**步骤编号**: ").append(step.getStep()).append("\n");
                        sb.append("**使用工具**: ").append(step.getToolToUse()).append("\n");

                        if (step.getToolParameters() != null) {
                            sb.append("**参数描述**: ").append(step.getToolParameters().getInstruction()).append("\n");
                            if (step.getToolParameters().getSqlQuery() != null) {
                                sb.append("**执行SQL**: \n```sql\n")
                                        .append(step.getToolParameters().getSqlQuery())
                                        .append("\n```\n");
                            }
                        }
                    }
                } catch (NumberFormatException e) {
                    // 忽略解析错误
                }

                sb.append("**执行结果**: \n```json\n").append(entry.getValue()).append("\n```\n\n");

                String analysisKey = stepKey + "_analysis";
                String analysisResult = executionResults.get(analysisKey);
                if (analysisResult != null && !analysisResult.isBlank()) {
                    sb.append("**Python 分析结果**: ").append(analysisResult).append("\n");
                }
            }
        }

        return sb.toString();
    }
}