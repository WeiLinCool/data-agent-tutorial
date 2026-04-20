package io.github.qifan777.server.agent.model;

import com.alibaba.cloud.ai.graph.OverAllState;
import io.github.qifan777.server.agent.DataAgentSpec;
import org.springframework.ai.document.Document;

import java.util.*;
import java.util.stream.Collectors;

public class Schema {

    private final List<Document> tableDocuments;
    private final List<Document> columnDocuments;

    public Schema(List<Document> tableDocuments, List<Document> columnDocuments) {
        this.tableDocuments = tableDocuments;
        this.columnDocuments = columnDocuments;
    }

    public static Schema fromState(OverAllState state) {
        List<Document> tableDocs = state.value(DataAgentSpec.Graph.StateKey.Recall.TABLE_SCHEMA, List.class)
                .orElse(List.of());
        List<Document> columnDocs = state.value(DataAgentSpec.Graph.StateKey.Recall.COLUMN_SCHEMA, List.class)
                .orElse(List.of());
        return new Schema(tableDocs, columnDocs);
    }

    public String buildSchemePrompt() {
        StringBuilder sb = new StringBuilder();
        
        Map<String, List<Document>> tablesGroupedByDatabaseId = tableDocuments.stream()
                .collect(Collectors.groupingBy(doc -> 
                    (String) doc.getMetadata().get(DataAgentSpec.Retrieval.DocumentMetadataKey.DATABASE_ID)));

        for (Map.Entry<String, List<Document>> entry : tablesGroupedByDatabaseId.entrySet()) {
            sb.append("Database ID: ").append(entry.getKey()).append("\n");
            
            for (Document tableDoc : entry.getValue()) {
                String tableId = (String) tableDoc.getMetadata().get(DataAgentSpec.Retrieval.DocumentMetadataKey.TABLE_ID);
                sb.append("Table: ").append(tableDoc.getText()).append("\n");
                
                List<Document> columnsForTable = columnDocuments.stream()
                        .filter(colDoc -> tableId.equals(
                                colDoc.getMetadata().get(DataAgentSpec.Retrieval.DocumentMetadataKey.TABLE_ID)))
                        .collect(Collectors.toList());
                
                for (Document colDoc : columnsForTable) {
                    sb.append("  Column: ").append(colDoc.getText()).append("\n");
                }
            }
        }
        
        return sb.toString();
    }
}