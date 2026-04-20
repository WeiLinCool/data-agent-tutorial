package io.github.qifan777.server.shared.datasource;

import io.github.qifan777.server.agent.model.SqlResultSet;
import lombok.extern.slf4j.Slf4j;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public final class ResultSetBuilder {

    public static SqlResultSet buildFrom(ResultSet rs) throws SQLException {
        var metaData = rs.getMetaData();
        int columnsCount = metaData.getColumnCount();

        List<String> rowHead = new ArrayList<>();
        for (int i = 1; i <= columnsCount; i++) {
            rowHead.add(metaData.getColumnLabel(i));
        }

        List<Map<String, String>> rawData = new ArrayList<>();
        int count = 0;

        while (rs.next() && count < 1000) {
            Map<String, String> kv = new HashMap<>();
            for (String h : rowHead) {
                String value = rs.getString(h);
                kv.put(h, value != null ? value : "");
            }
            rawData.add(kv);
            count++;
        }

        List<String> cleanedHead = cleanColumnNames(rowHead);
        List<Map<String, String>> cleanedData = cleanResultSet(rawData);

        return new SqlResultSet(cleanedHead, cleanedData);
    }

    private static List<String> cleanColumnNames(List<String> columnNames) {
        return columnNames.stream()
                .map(name -> name.replace("`", "").replace("\"", ""))
                .collect(Collectors.toList());
    }

    private static List<Map<String, String>> cleanResultSet(List<Map<String, String>> data) {
        return data.stream()
                .map(row -> {
                    Map<String, String> cleanedRow = new HashMap<>();
                    for (Map.Entry<String, String> entry : row.entrySet()) {
                        String cleanedKey = entry.getKey().replace("`", "").replace("\"", "");
                        cleanedRow.put(cleanedKey, entry.getValue());
                    }
                    return cleanedRow;
                })
                .collect(Collectors.toList());
    }
}