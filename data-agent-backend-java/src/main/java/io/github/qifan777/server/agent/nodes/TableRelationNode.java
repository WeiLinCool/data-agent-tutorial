package io.github.qifan777.server.agent.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.qifan777.server.agent.DataAgentSpec;
import io.github.qifan777.server.dataset.scheme.domain.DbColumn;
import io.github.qifan777.server.dataset.scheme.domain.DbForeignKey;
import io.github.qifan777.server.dataset.scheme.domain.DbTable;
import io.github.qifan777.server.dataset.scheme.mapper.DbColumnMapper;
import io.github.qifan777.server.dataset.scheme.mapper.DbForeignKeyMapper;
import io.github.qifan777.server.dataset.scheme.mapper.DbTableMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
public class TableRelationNode implements NodeAction {

    private final DbTableMapper dbTableMapper;
    private final DbColumnMapper dbColumnMapper;
    private final DbForeignKeyMapper dbForeignKeyMapper;

    public TableRelationNode(DbTableMapper dbTableMapper, DbColumnMapper dbColumnMapper,
                             DbForeignKeyMapper dbForeignKeyMapper) {
        this.dbTableMapper = dbTableMapper;
        this.dbColumnMapper = dbColumnMapper;
        this.dbForeignKeyMapper = dbForeignKeyMapper;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        List<Document> tableDocs = state.value(DataAgentSpec.Graph.StateKey.Recall.TABLE_SCHEMA, List.class)
                .orElse(List.of());
        List<Document> columnDocs = state.value(DataAgentSpec.Graph.StateKey.Recall.COLUMN_SCHEMA, List.class)
                .orElse(List.of());

        Set<UUID> tableIds = tableDocs.stream()
                .map(doc -> {
                    Object tableId = doc.getMetadata().get(DataAgentSpec.Retrieval.DocumentMetadataKey.TABLE_ID);
                    if (tableId instanceof UUID) return (UUID) tableId;
                    if (tableId instanceof String) return UUID.fromString((String) tableId);
                    return null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<UUID> columnIds = columnDocs.stream()
                .map(doc -> {
                    Object columnId = doc.getMetadata().get(DataAgentSpec.Retrieval.DocumentMetadataKey.COLUMN_ID);
                    if (columnId instanceof UUID) return (UUID) columnId;
                    if (columnId instanceof String) return UUID.fromString((String) columnId);
                    return null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<DbTable> tables = dbTableMapper.findByIdsList(new ArrayList<>(tableIds));
        List<DbColumn> columns = dbColumnMapper.findByTableIdsList(new ArrayList<>(tableIds));
        List<DbForeignKey> foreignKeys = dbForeignKeyMapper.findBySourceColumnIdsList(new ArrayList<>(columnIds));

        Map<UUID, DbTable> tableMap = tables.stream()
                .collect(Collectors.toMap(DbTable::getId, t -> t));

        Map<UUID, DbColumn> columnMap = columns.stream()
                .collect(Collectors.toMap(DbColumn::getId, c -> c));

        StringBuilder sb = new StringBuilder();
        sb.append("## 表关系\n\n");

        for (DbForeignKey fk : foreignKeys) {
            DbColumn sourceColumn = columnMap.get(fk.getSourceColumnId());
            DbColumn targetColumn = columnMap.get(fk.getTargetColumnId());

            if (sourceColumn != null && targetColumn != null) {
                DbTable sourceTable = tableMap.get(sourceColumn.getTableId());
                DbTable targetTable = tableMap.get(targetColumn.getTableId());

                if (sourceTable != null && targetTable != null) {
                    sb.append(sourceTable.getName()).append(".").append(sourceColumn.getName())
                            .append(" = ")
                            .append(targetTable.getName()).append(".").append(targetColumn.getName())
                            .append("\n");
                }
            }
        }

        String tableRelationOutput = sb.toString();
        log.info("Table relation output: {}", tableRelationOutput);

        Map<String, Object> result = new HashMap<>();
        result.put(DataAgentSpec.Graph.StateKey.Recall.TABLE_RELATION, tableRelationOutput);
        return result;
    }
}