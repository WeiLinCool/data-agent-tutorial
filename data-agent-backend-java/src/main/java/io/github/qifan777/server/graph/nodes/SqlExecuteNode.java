package io.github.qifan777.server.graph.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.agent.model.DisplaySpec;
import io.github.qifan777.server.agent.model.Plan;
import io.github.qifan777.server.agent.model.SqlResultSet;
import io.github.qifan777.server.shared.datasource.ResultSetBuilder;
import io.github.qifan777.server.shared.datasource.SqliteSchemaDataSourceProvider;
import io.github.qifan777.server.shared.json.JsonUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class SqlExecuteNode implements NodeAction {

    @Override
    public Map<String, Object> apply(OverAllState state) {
        int currentStep = state.value(DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, 1).orElse(1);
        String sql = state.value(DataAgentSpec.Graph.StateKey.Execution.SQL_GENERATION_RESULT, "").orElse("");
        String databaseId = state.value(DataAgentSpec.Graph.StateKey.Input.DATABASE_ID, "").orElse("");

        SqlResultSet resultSetWrapper;
        try (var connection = SqliteSchemaDataSourceProvider.getDataSource(databaseId).getConnection()) {
            resultSetWrapper = ResultSetBuilder.buildFrom(connection.createStatement().executeQuery(sql));
        } catch (Exception e) {
            throw new RuntimeException("SQL execution failed: " + e.getMessage(), e);
        }

        log.info("SQL execution result: {}", resultSetWrapper);

        DisplaySpec displaySpec = buildDisplaySpec(resultSetWrapper);
        log.info("Display spec: {}", displaySpec);

        Plan.getCurrentStep(state).getToolParameters().setSqlQuery(sql);

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Planning.CURRENT_STEP, currentStep + 1);
        result.put(DataAgentSpec.Graph.StateKey.Execution.SQL_EXECUTION_RESULT, 
                new Result(resultSetWrapper, displaySpec));
        result.put(DataAgentSpec.Graph.StateKey.Planning.EXECUTION_OUTPUT, 
                Map.of("step_" + currentStep, JsonUtil.toJson(resultSetWrapper)));

        return result;
    }

    private DisplaySpec buildDisplaySpec(SqlResultSet resultSetWrapper) {
        if (resultSetWrapper.getColumn().isEmpty()) {
            return new DisplaySpec("table", "SQL已生成，等待外部执行", null, List.of());
        }

        String xAxis = resultSetWrapper.getColumn().stream().findFirst().orElse(null);
        List<String> yAxis = resultSetWrapper.getColumn().stream()
                .skip(1)
                .collect(java.util.stream.Collectors.toList());

        return new DisplaySpec("table", "SQL执行结果", xAxis, yAxis);
    }

    @Data
    public static class Result {
        private final SqlResultSet resultSet;
        private final DisplaySpec display;

        public Result(SqlResultSet resultSet, DisplaySpec display) {
            this.resultSet = resultSet;
            this.display = display;
        }
    }
}