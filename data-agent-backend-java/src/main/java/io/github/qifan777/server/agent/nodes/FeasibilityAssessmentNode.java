package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.Schema;
import io.github.qifan777.server.agent.prompt.PromptManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class FeasibilityAssessmentNode implements NodeAction {

    private final ChatModel chatModel;
    private final PromptManager promptManager;

    public FeasibilityAssessmentNode(ChatModel chatModel, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String rewriteQuery = state.value(DataAgentSpec.Graph.StateKey.Recall.REWRITE_QUERY, "").orElse("");
        String evidence = state.value(DataAgentSpec.Graph.StateKey.Recall.EVIDENCE, "").orElse("");
        Schema schemaDto = Schema.fromState(state);

        String prompt = promptManager.getFeasibilityAssessmentPromptTemplate().render(Map.of(
                "query", rewriteQuery,
                "evidence", evidence,
                "schema", schemaDto.buildSchemePrompt()
        ));

        String output = ChatClient.create(chatModel)
                .prompt()
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .user(prompt)
                .call()
                .content();

        log.info("Feasibility assessment output: {}", output);

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Execution.FEASIBILITY_RESULT, output);
        return result;
    }
}