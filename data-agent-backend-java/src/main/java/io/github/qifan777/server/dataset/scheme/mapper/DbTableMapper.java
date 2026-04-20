package io.github.qifan777.server.dataset.scheme.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.github.qifan777.server.dataset.scheme.domain.DbTable;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

@Mapper
public interface DbTableMapper extends BaseMapper<DbTable> {

    @Select("SELECT * FROM db_table WHERE database_id = #{databaseId}")
    List<DbTable> findByDatabaseId(@Param("databaseId") String databaseId);

    @Select("SELECT t.*, c.id as column_id, c.name as column_name, c.type as column_type, " +
            "c.description as column_description, c.is_primary_key as column_is_primary_key, c.table_id as column_table_id " +
            "FROM db_table t " +
            "LEFT JOIN db_column c ON t.id = c.table_id " +
            "WHERE t.database_id = #{databaseId} AND t.name IN (${names})")
    List<DbTable> findByDatabaseIdAndNames(@Param("databaseId") String databaseId, @Param("names") String names);

    default List<DbTable> findByDatabaseIdAndNamesList(String databaseId, List<String> names) {
        if (names == null || names.isEmpty()) {
            return findByDatabaseId(databaseId);
        }
        String namesStr = names.stream()
                .map(n -> "'" + n.replace("'", "''") + "'")
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return findByDatabaseIdAndNames(databaseId, namesStr);
    }

    @Select("SELECT * FROM db_table WHERE id IN (${ids})")
    List<DbTable> findByIds(@Param("ids") String ids);

    default List<DbTable> findByIdsList(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String idsStr = ids.stream()
                .map(UUID::toString)
                .map(n -> "'" + n + "'")
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return findByIds(idsStr);
    }
}