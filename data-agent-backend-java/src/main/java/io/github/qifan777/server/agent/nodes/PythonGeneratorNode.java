package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.Plan;
import io.github.qifan777.server.agent.model.Schema;
import io.github.qifan777.server.agent.prompt.PromptManager;
import io.github.qifan777.server.graph.nodes.SqlExecuteNode;
import io.github.qifan777.server.shared.json.JsonUtil;
import io.github.qifan777.server.shared.markdown.MarkdownParserUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class PythonGeneratorNode implements NodeAction {

    private final ChatModel chatModel;
    private final PromptManager promptManager;

    public PythonGeneratorNode(ChatModel chatModel, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        log.info("apply PythonGeneratorNode");

        Schema schemaDto = Schema.fromState(state);
        SqlExecuteNode.Result result = state.value(
                DataAgentSpec.Graph.StateKey.Execution.SQL_EXECUTION_RESULT, 
                SqlExecuteNode.Result.class
        ).orElseThrow(() -> new RuntimeException("SQL execution result not found"));

        PlanStep executionStep = Plan.getCurrentStep(state);

        String prompt = promptManager.getPythonGeneratorPromptTemplate().render(Map.of(
                "python_memory", "500",
                "python_timeout", "500",
                "database_schema", schemaDto.buildSchemePrompt(),
                "sample_input", JsonUtil.toJson(result.getResultSet().getData()),
                "plan_description", JsonUtil.toJson(executionStep.getToolParameters())
        ));

        String pythonCode = ChatClient.create(chatModel)
                .prompt()
                .system(prompt)
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .call()
                .content();

        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put(DataAgentSpec.Graph.StateKey.Execution.PYTHON_GENERATION_RESULT, 
                MarkdownParserUtil.extractRawText(pythonCode));
        return resultMap;
    }
}