package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.Plan;
import io.github.qifan777.server.agent.model.Schema;
import io.github.qifan777.server.agent.prompt.PromptManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class PlannerNode implements NodeAction {

    private final ChatModel chatModel;
    private final PromptManager promptManager;

    public PlannerNode(ChatModel chatModel, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String rewriteQuery = state.value(DataAgentSpec.Graph.StateKey.Recall.REWRITE_QUERY, "").orElse("");
        Schema schemaDto = Schema.fromState(state);
        String feedbackContent = state.value(DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_FEEDBACK, "").orElse("");
        String schemePrompt = schemaDto.buildSchemePrompt();
        String evidence = state.value(DataAgentSpec.Graph.StateKey.Recall.EVIDENCE, "").orElse("");

        BeanOutputConverter<Plan> beanOutputConverter = new BeanOutputConverter<>(Plan.class);

        String prompt = promptManager.getPlannerPromptTemplate().render(Map.of(
                "user_question", rewriteQuery,
                "schema", schemePrompt,
                "evidence", evidence,
                "semantic_model", "",
                "plan_validation_error", feedbackContent,
                "format", beanOutputConverter.getFormat()
        ));

        String plan = ChatClient.create(chatModel)
                .prompt()
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .user(prompt)
                .call()
                .content();

        log.info("Generated plan: {}", plan);

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Planning.PLAN, plan);
        return result;
    }
}