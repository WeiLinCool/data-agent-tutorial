package io.github.qifan777.server.shared.datasource;

import io.github.qifan777.server.agent.model.SqlResultSet;
import lombok.extern.slf4j.Slf4j;
import org.sqlite.SQLiteDataSource;

import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;

@Slf4j
public final class SqliteSchemaDataSourceProvider implements SchemaDataSourceProvider {

    private static final ConcurrentHashMap<String, DataSource> dataSourceCache = new ConcurrentHashMap<>();
    private static final SqliteSchemaDataSourceProvider INSTANCE = new SqliteSchemaDataSourceProvider();

    private SqliteSchemaDataSourceProvider() {}

    public static SqliteSchemaDataSourceProvider getInstance() {
        return INSTANCE;
    }

    @Override
    public DataSource get(String databaseId) {
        return dataSourceCache.computeIfAbsent(databaseId, id -> {
            SQLiteDataSource dataSource = new SQLiteDataSource();
            dataSource.setUrl("jdbc:sqlite::resource:dev_20240627/dev_databases/" + id + "/" + id + ".sqlite");
            return dataSource;
        });
    }

    public static DataSource getDataSource(String databaseId) {
        return INSTANCE.get(databaseId);
    }
}