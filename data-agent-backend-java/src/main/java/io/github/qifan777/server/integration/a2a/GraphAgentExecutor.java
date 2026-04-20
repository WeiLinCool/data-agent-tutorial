package io.github.qifan777.server.integration.a2a;

import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.streaming.OutputType;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import io.a2a.server.agentexecution.AgentExecutor;
import io.a2a.server.agentexecution.RequestContext;
import io.a2a.server.events.EventQueue;
import io.a2a.server.tasks.TaskStore;
import io.a2a.server.tasks.TaskUpdater;
import io.a2a.spec.*;
import io.github.qifan777.server.agent.DataAgentSpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
public class GraphAgentExecutor implements AgentExecutor {

    private final StateGraph stateGraph;
    private final TaskStore taskStore;
    private final MemorySaver saver = new MemorySaver();

    public GraphAgentExecutor(StateGraph stateGraph, TaskStore taskStore) {
        this.stateGraph = stateGraph;
        this.taskStore = taskStore;
    }

    @Override
    public void execute(RequestContext context, EventQueue eventQueue) {
        var taskUpdater = new TaskUpdater(context, eventQueue);
        var artifactNum = new AtomicInteger();

        var compiledGraph = stateGraph.compile(
                CompileConfig.builder()
                        .saverConfig(SaverConfig.builder().register(saver).build())
                        .interruptBefore(DataAgentSpec.Graph.Node.INTERRUPT_NODE)
                        .build()
        );

        var message = context.getMessage();
        var existingTask = message.getTaskId() != null ? taskStore.get(message.getTaskId()) : null;

        if (existingTask != null) {
            var runnableConfig = RunnableConfig.builder().threadId(existingTask.getId()).build();
            var approved = message.getMetadata().get(DataAgentSpec.MessageMetadataKey.CONFIRMATION_APPROVED);
            var feedback = message.getMetadata().get(DataAgentSpec.MessageMetadataKey.CONFIRMATION_FEEDBACK);

            var resumedConfig = compiledGraph.updateState(
                    runnableConfig,
                    Map.of(
                            DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_APPROVED, approved,
                            DataAgentSpec.Graph.StateKey.HumanReview.CONFIRMATION_FEEDBACK, feedback
                    )
            );

            compiledGraph.stream(null, resumedConfig)
                    .doOnNext(nodeOutput -> handleNodeOutput(nodeOutput, taskUpdater, artifactNum))
                    .doOnComplete(() -> onComplete(compiledGraph, taskUpdater, runnableConfig))
                    .blockLast();
            return;
        }

        var newTask = newTask(message);
        if (eventQueue != null) {
            eventQueue.enqueueEvent(newTask);
        }

        String input = null;
        for (Part part : message.getParts()) {
            if (part instanceof TextPart) {
                input = ((TextPart) part).getText();
                break;
            }
        }

        var runnableConfig = RunnableConfig.builder().threadId(newTask.getId()).build();

        compiledGraph.stream(
                Map.of(
                        DataAgentSpec.Graph.StateKey.Input.USER_INPUT, input,
                        DataAgentSpec.Graph.StateKey.Input.DATABASE_ID, 
                        message.getMetadata().get(DataAgentSpec.MessageMetadataKey.DATABASE_ID)
                ),
                runnableConfig
        )
                .doOnNext(nodeOutput -> handleNodeOutput(nodeOutput, taskUpdater, artifactNum))
                .doOnComplete(() -> onComplete(compiledGraph, taskUpdater, runnableConfig))
                .blockLast();
    }

    @Override
    public void cancel(RequestContext context, EventQueue eventQueue) {
    }

    private void handleNodeOutput(NodeOutput nodeOutput, TaskUpdater taskUpdater, AtomicInteger artifactNum) {
        if (nodeOutput instanceof StreamingOutput<?> streamingOutput) {
            switch (streamingOutput.getOutputType()) {
                case OutputType.GRAPH_NODE_STREAMING -> {
                    var message = streamingOutput.message();
                    if (message != null) {
                        taskUpdater.addArtifact(
                                List.of(new TextPart(message.getText())),
                                String.valueOf(artifactNum.incrementAndGet()),
                                streamingOutput.node(),
                                Map.of("outputType", streamingOutput.getOutputType())
                        );
                    }
                }
                case OutputType.GRAPH_NODE_FINISHED -> taskUpdater.addArtifact(
                        List.of(new DataPart(streamingOutput.state().data())),
                        String.valueOf(artifactNum.incrementAndGet()),
                        streamingOutput.node(),
                        Map.of("outputType", streamingOutput.getOutputType())
                );
                default -> {}
            }
            return;
        }

        taskUpdater.addArtifact(
                List.of(new DataPart(nodeOutput.state().data())),
                String.valueOf(artifactNum.incrementAndGet()),
                nodeOutput.node(),
                Map.of()
        );
    }

    private Task newTask(Message request) {
        String contextId = request.getContextId();
        if (contextId == null || contextId.isEmpty()) {
            contextId = UUID.randomUUID().toString();
        }

        String id = UUID.randomUUID().toString();
        if (request.getTaskId() != null && !request.getTaskId().isEmpty()) {
            id = request.getTaskId();
        }

        return new Task(id, contextId, new TaskStatus(TaskState.SUBMITTED), null, List.of(request), null);
    }

    private void onComplete(CompiledGraph compiledGraph, TaskUpdater taskUpdater, RunnableConfig runnableConfig) {
        var stateSnapshot = compiledGraph.getState(runnableConfig);
        if (stateSnapshot.next().equals(List.of(DataAgentSpec.Graph.Node.INTERRUPT_NODE))) {
            taskUpdater.requiresInput();
        }
    }
}