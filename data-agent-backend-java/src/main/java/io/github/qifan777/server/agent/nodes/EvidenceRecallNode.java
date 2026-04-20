package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.EvidenceQueryRewriteResult;
import io.github.qifan777.server.agent.prompt.PromptManager;
import io.github.qifan777.server.dataset.knowledge.mapper.QuestionKnowledgeMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
public class EvidenceRecallNode implements NodeAction {

    private final ChatModel chatModel;
    private final VectorStore vectorStore;
    private final QuestionKnowledgeMapper questionKnowledgeMapper;
    private final PromptManager promptManager;

    public EvidenceRecallNode(ChatModel chatModel, VectorStore vectorStore,
                              QuestionKnowledgeMapper questionKnowledgeMapper, PromptManager promptManager) {
        this.chatModel = chatModel;
        this.vectorStore = vectorStore;
        this.questionKnowledgeMapper = questionKnowledgeMapper;
        this.promptManager = promptManager;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String userInput = state.value(DataAgentSpec.Graph.StateKey.Input.USER_INPUT, "").orElse("");
        String databaseId = state.value(DataAgentSpec.Graph.StateKey.Input.DATABASE_ID, "").orElse("");
        String multiTurn = state.value(DataAgentSpec.Graph.StateKey.Input.MULTI_TURN_CONTEXT, "(无)").orElse("(无)");

        BeanOutputConverter<EvidenceQueryRewriteResult> beanOutputConverter = 
                new BeanOutputConverter<>(EvidenceQueryRewriteResult.class);

        String rewritePrompt = promptManager.getEvidenceQueryRewritePromptTemplate().render(Map.of(
                "latest_query", userInput,
                "format", beanOutputConverter.getFormat(),
                "multi_turn", multiTurn
        ));

        log.info("Rewrite prompt: {}", rewritePrompt);

        String rewriteResponse = ChatClient.create(chatModel)
                .prompt()
                .options(OpenAiChatOptions.builder()
                        .extraBody(Map.of("enable_thinking", false))
                        .build())
                .user(rewritePrompt)
                .call()
                .content();

        if (rewriteResponse == null) {
            throw new IllegalArgumentException("Invalid rewrite response");
        }

        log.info("Rewrite response: {}", rewriteResponse);

        EvidenceQueryRewriteResult convert = new BeanOutputConverter<>(EvidenceQueryRewriteResult.class)
                .convert(rewriteResponse);

        if (convert == null) {
            throw new IllegalArgumentException("Invalid rewrite response");
        }

        String rewriteQuery = convert.getStandaloneQuery();

        List<Document> terms = retrieveGlossaryKnowledge(rewriteQuery, databaseId);
        List<Document> knowledgeDocs = retrieveKnowledge(rewriteQuery, databaseId);

        String glossaryKnowledgeText = terms.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n"));

        List<UUID> ids = knowledgeDocs.stream()
                .map(doc -> {
                    Object knowledgeId = doc.getMetadata().get(DataAgentSpec.Retrieval.DocumentMetadataKey.KNOWLEDGE_ID);
                    if (knowledgeId instanceof UUID) {
                        return (UUID) knowledgeId;
                    } else if (knowledgeId instanceof String) {
                        try {
                            return UUID.fromString((String) knowledgeId);
                        } catch (Exception e) {
                            return null;
                        }
                    }
                    return null;
                })
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        int invalidKnowledgeIdCount = knowledgeDocs.size() - ids.size();
        if (invalidKnowledgeIdCount > 0) {
            log.warn("Skipped {} recalled knowledge docs due to invalid knowledgeId metadata", invalidKnowledgeIdCount);
        }

        String questionKnowledgeText = questionKnowledgeMapper.findByIdsList(ids).stream()
                .map(k -> "来源：" + k.getDatabaseId() + " Q: " + k.getQuestion() + " A: " + k.getAnswer())
                .collect(Collectors.joining("\n"));

        String glossaryPrompt = promptManager.getBusinessKnowledgePromptTemplate().render(Map.of(
                "businessKnowledge", glossaryKnowledgeText.isEmpty() ? "无" : glossaryKnowledgeText
        ));

        String knowledgePrompt = promptManager.getAgentKnowledgePromptTemplate().render(Map.of(
                "agentKnowledge", questionKnowledgeText.isEmpty() ? "无" : questionKnowledgeText
        ));

        String evidence = (questionKnowledgeText.isEmpty() && glossaryKnowledgeText.isEmpty()) 
                ? "无" : glossaryPrompt + "\n" + knowledgePrompt;

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Recall.EVIDENCE, evidence);
        result.put(DataAgentSpec.Graph.StateKey.Recall.REWRITE_QUERY, rewriteQuery);
        return result;
    }

    public List<Document> retrieveGlossaryKnowledge(String question, String databaseId) {
        FilterExpressionBuilder builder = new FilterExpressionBuilder();
        var filterExpression = builder.and(
                builder.eq(DataAgentSpec.Retrieval.DocumentMetadataKey.VECTOR_TYPE,
                        DataAgentSpec.Retrieval.VectorType.GLOSSARY_KNOWLEDGE),
                builder.eq(DataAgentSpec.Retrieval.DocumentMetadataKey.DATABASE_ID, databaseId)
        ).build();

        SearchRequest request = SearchRequest.builder()
                .query(question)
                .filterExpression(filterExpression)
                .topK(4)
                .build();

        return vectorStore.similaritySearch(request);
    }

    public List<Document> retrieveKnowledge(String question, String databaseId) {
        FilterExpressionBuilder builder = new FilterExpressionBuilder();
        var expression = builder.and(
                builder.eq(DataAgentSpec.Retrieval.DocumentMetadataKey.VECTOR_TYPE,
                        DataAgentSpec.Retrieval.VectorType.QUESTION_KNOWLEDGE),
                builder.eq(DataAgentSpec.Retrieval.DocumentMetadataKey.DATABASE_ID, databaseId)
        ).build();

        SearchRequest request = SearchRequest.builder()
                .query(question)
                .filterExpression(expression)
                .topK(4)
                .build();

        return vectorStore.similaritySearch(request);
    }
}