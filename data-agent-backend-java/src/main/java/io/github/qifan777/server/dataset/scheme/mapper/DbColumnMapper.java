package io.github.qifan777.server.dataset.scheme.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.github.qifan777.server.dataset.scheme.domain.DbColumn;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

@Mapper
public interface DbColumnMapper extends BaseMapper<DbColumn> {

    @Select("SELECT c.*, t.name as table_name, t.description as table_description, t.database_id as table_database_id " +
            "FROM db_column c " +
            "LEFT JOIN db_table t ON c.table_id = t.id " +
            "WHERE c.table_id IN (${tableIds})")
    List<DbColumn> findByTableIds(@Param("tableIds") String tableIds);

    default List<DbColumn> findByTableIdsList(List<UUID> tableIds) {
        if (tableIds == null || tableIds.isEmpty()) {
            return List.of();
        }
        String idsStr = tableIds.stream()
                .map(UUID::toString)
                .map(n -> "'" + n + "'")
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return findByTableIds(idsStr);
    }

    @Select("SELECT * FROM db_column WHERE id IN (${ids})")
    List<DbColumn> findByIds(@Param("ids") String ids);

    default List<DbColumn> findByIdsList(List<UUID> ids) {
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