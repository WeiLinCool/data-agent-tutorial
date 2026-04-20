package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.prompt.PromptManager;
import io.github.qifan777.server.shared.json.JsonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class PythonAnalyzeNode implements NodeAction {

    private final ChatModel chatModel;
    private final PromptManager promptManager;

    public PythonAnalyzeNode(ChatModel chatModel, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String pythonExecutionResult = state.value(DataAgentSpec.Graph.StateKey.Execution.PYTHON_EXECUTION_RESULT, "")
                .orElse("");

        String prompt = promptManager.getPythonAnalyzePromptTemplate().render(Map.of(
                "python_output", pythonExecutionResult
        ));

        String analysis = ChatClient.create(chatModel)
                .prompt()
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .user(prompt)
                .call()
                .content();

        log.info("Python analysis output: {}", analysis);

        int currentStep = state.value(DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, 1).orElse(1);
        Map<String, String> executionOutput = state.value(
                DataAgentSpec.Graph.StateKey.Planning.EXECUTION_OUTPUT,
                Map.class
        ).orElse(new HashMap<>());

        executionOutput.put("step_" + currentStep + "_analysis", analysis);

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, currentStep + 1);
        result.put(DataAgentSpec.Graph.StateKey.Planning.EXECUTION_OUTPUT, executionOutput);
        return result;
    }
}