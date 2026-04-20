package io.github.qifan777.server.integration.a2a;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.io.JsonEOFException;
import io.a2a.common.A2AHeaders;
import io.a2a.server.ServerCallContext;
import io.a2a.server.auth.UnauthenticatedUser;
import io.a2a.server.extensions.A2AExtensions;
import io.a2a.spec.*;
import io.a2a.transport.jsonrpc.handler.JSONRPCHandler;
import io.a2a.util.Utils;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.FlowAdapters;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.util.*;
import java.util.concurrent.Flow;

@Slf4j
@RestController
public class A2AController {

    private static final String METHOD_NAME_KEY = "methodName";
    private static final String HEADERS_KEY = "headers";

    private final HttpServletRequest request;
    private final JSONRPCHandler jsonRpcHandler;

    public A2AController(HttpServletRequest request, JSONRPCHandler jsonRpcHandler) {
        this.request = request;
        this.jsonRpcHandler = jsonRpcHandler;
    }

    @PostConstruct
    public void init() {
    }

    @GetMapping(value = "/.well-known/agent-card.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public AgentCard agentJson() {
        return jsonRpcHandler.getAgentCard();
    }

    @PostMapping(
            value = "/a2a/jsonrpc",
            produces = {MediaType.TEXT_EVENT_STREAM_VALUE, MediaType.APPLICATION_JSON_VALUE}
    )
    public Object handleRequest(@RequestBody String body) {
        boolean streaming = false;
        var context = createCallContext();
        JSONRPCResponse<?> nonStreamingResponse = null;
        Flux<? extends JSONRPCResponse<?>> streamingResponse = null;
        JSONRPCErrorResponse error = null;

        try {
            var node = Utils.OBJECT_MAPPER.readTree(body);
            var method = node.get("method");
            streaming = method != null && (
                    SendStreamingMessageRequest.METHOD.equals(method.asText()) ||
                    TaskResubscriptionRequest.METHOD.equals(method.asText())
            );

            String methodName = null;
            if (method != null && method.isTextual()) {
                methodName = method.asText();
            }
            if (methodName != null) {
                context.getState().put(METHOD_NAME_KEY, methodName);
            }

            if (streaming) {
                var rpcRequest = Utils.OBJECT_MAPPER.treeToValue(node, StreamingJSONRPCRequest.class);
                streamingResponse = processStreamingRequest(rpcRequest, context);
            } else {
                var rpcRequest = Utils.OBJECT_MAPPER.treeToValue(node, NonStreamingJSONRPCRequest.class);
                nonStreamingResponse = processNonStreamingRequest(rpcRequest, context);
            }
        } catch (JsonProcessingException e) {
            error = handleError(e);
        } catch (Throwable t) {
            error = new JSONRPCErrorResponse(null, new InternalError(t.getMessage()));
        }

        if (error != null) {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Utils.toJsonString(error));
        }

        if (streaming) {
            var emitter = new SseEmitter(0L);
            var flux = streamingResponse != null ? streamingResponse : 
                    Flux.just(new JSONRPCErrorResponse(null, new InternalError("Streaming response is null")));

            flux.subscribe(
                    response -> {
                        try {
                            emitter.send(SseEmitter.event().data(Utils.toJsonString(response)));
                        } catch (Exception e) {
                            emitter.completeWithError(e);
                        }
                    },
                    e -> {
                        log.error("SSE transport failed", e);
                        emitter.completeWithError(e);
                    },
                    () -> emitter.complete()
            );
            return emitter;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(Utils.toJsonString(nonStreamingResponse));
    }

    private JSONRPCErrorResponse handleError(JsonProcessingException exception) {
        Object id = null;
        JSONRPCError jsonRpcError;

        if (exception.getCause() instanceof JsonParseException) {
            jsonRpcError = new JSONParseError();
        } else if (exception instanceof JsonEOFException) {
            jsonRpcError = new JSONParseError(exception.getMessage());
        } else if (exception instanceof MethodNotFoundJsonMappingException) {
            id = ((MethodNotFoundJsonMappingException) exception).getId();
            jsonRpcError = new MethodNotFoundError();
        } else if (exception instanceof InvalidParamsJsonMappingException) {
            id = ((InvalidParamsJsonMappingException) exception).getId();
            jsonRpcError = new InvalidParamsError();
        } else if (exception instanceof IdJsonMappingException) {
            id = ((IdJsonMappingException) exception).getId();
            jsonRpcError = new InvalidRequestError();
        } else {
            jsonRpcError = new InvalidRequestError();
        }

        return new JSONRPCErrorResponse(id, jsonRpcError);
    }

    private JSONRPCResponse<?> processNonStreamingRequest(
            NonStreamingJSONRPCRequest<?> request,
            ServerCallContext context
    ) {
        if (request instanceof GetTaskRequest) {
            return jsonRpcHandler.onGetTask((GetTaskRequest) request, context);
        } else if (request instanceof CancelTaskRequest) {
            return jsonRpcHandler.onCancelTask((CancelTaskRequest) request, context);
        } else if (request instanceof SetTaskPushNotificationConfigRequest) {
            return jsonRpcHandler.setPushNotificationConfig((SetTaskPushNotificationConfigRequest) request, context);
        } else if (request instanceof GetTaskPushNotificationConfigRequest) {
            return jsonRpcHandler.getPushNotificationConfig((GetTaskPushNotificationConfigRequest) request, context);
        } else if (request instanceof SendMessageRequest) {
            return jsonRpcHandler.onMessageSend((SendMessageRequest) request, context);
        } else if (request instanceof ListTaskPushNotificationConfigRequest) {
            return jsonRpcHandler.listPushNotificationConfig((ListTaskPushNotificationConfigRequest) request, context);
        } else if (request instanceof DeleteTaskPushNotificationConfigRequest) {
            return jsonRpcHandler.deletePushNotificationConfig((DeleteTaskPushNotificationConfigRequest) request, context);
        } else if (request instanceof GetAuthenticatedExtendedCardRequest) {
            return jsonRpcHandler.onGetAuthenticatedExtendedCardRequest(
                    (GetAuthenticatedExtendedCardRequest) request, context);
        } else {
            return generateErrorResponse(request, new UnsupportedOperationError());
        }
    }

    private Flux<? extends JSONRPCResponse<?>> processStreamingRequest(
            JSONRPCRequest<?> request,
            ServerCallContext context
    ) {
        Flow.Publisher<? extends JSONRPCResponse<?>> publisher;

        if (request instanceof SendStreamingMessageRequest) {
            publisher = jsonRpcHandler.onMessageSendStream((SendStreamingMessageRequest) request, context);
        } else if (request instanceof TaskResubscriptionRequest) {
            publisher = jsonRpcHandler.onResubscribeToTask((TaskResubscriptionRequest) request, context);
        } else {
            return Flux.just(generateErrorResponse(request, new UnsupportedOperationError()));
        }

        return Flux.from(FlowAdapters.toPublisher(publisher));
    }

    private JSONRPCResponse<?> generateErrorResponse(JSONRPCRequest<?> request, JSONRPCError error) {
        return new JSONRPCErrorResponse(request.getId(), error);
    }

    private ServerCallContext createCallContext() {
        var user = UnauthenticatedUser.INSTANCE;
        var state = new HashMap<String, Object>();
        var requestHeaders = new HashMap<String, String>();

        for (String name : Collections.list(request.getHeaderNames())) {
            requestHeaders.put(name, request.getHeader(name));
        }
        state.put(HEADERS_KEY, requestHeaders);

        var extensionHeaderValues = new ArrayList<String>();
        for (String header : Collections.list(request.getHeaders(A2AHeaders.X_A2A_EXTENSIONS))) {
            extensionHeaderValues.add(header);
        }
        var requestedExtensions = A2AExtensions.getRequestedExtensions(extensionHeaderValues);

        return new ServerCallContext(user, state, requestedExtensions);
    }
}