package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.Plan;
import io.github.qifan777.server.agent.model.Schema;
import io.github.qifan777.server.agent.prompt.PromptManager;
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
public class SqlGeneratorNode implements NodeAction {

    private final ChatModel chatModel;
    private final PromptManager promptManager;

    public SqlGeneratorNode(ChatModel chatModel, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        PlanStep step = Plan.getCurrentStep(state);
        String instruction = step.getToolParameters().getInstruction();
        if (instruction == null) {
            throw new RuntimeException("sql 生成步骤 instruction为空");
        }

        Schema schemaDto = Schema.fromState(state);
        String rewriteQuery = state.value(DataAgentSpec.Graph.StateKey.Recall.REWRITE_QUERY, "").orElse("");
        String evidence = state.value(DataAgentSpec.Graph.StateKey.Recall.EVIDENCE, "").orElse("");
        String dialect = "mysql";

        String sqlPrompt = promptManager.getNewSqlGeneratorPromptTemplate().render(Map.of(
                "dialect", dialect,
                "question", rewriteQuery,
                "schema_info", schemaDto.buildSchemePrompt(),
                "evidence", evidence,
                "execution_description", instruction
        ));

        String sql = ChatClient.create(chatModel)
                .prompt()
                .system(sqlPrompt)
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .call()
                .content();

        log.info("Generated SQL: {}", sql);

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Execution.SQL_GENERATION_RESULT, 
                MarkdownParserUtil.extractRawText(sql));
        return result;
    }
}