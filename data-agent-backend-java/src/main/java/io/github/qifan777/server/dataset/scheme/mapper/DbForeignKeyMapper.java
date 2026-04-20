package io.github.qifan777.server.dataset.scheme.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.github.qifan777.server.dataset.scheme.domain.DbForeignKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

@Mapper
public interface DbForeignKeyMapper extends BaseMapper<DbForeignKey> {

    @Select("SELECT * FROM db_foreign_key WHERE source_column_id IN (${columnIds})")
    List<DbForeignKey> findBySourceColumnIds(@Param("columnIds") String columnIds);

    default List<DbForeignKey> findBySourceColumnIdsList(List<UUID> columnIds) {
        if (columnIds == null || columnIds.isEmpty()) {
            return List.of();
        }
        String idsStr = columnIds.stream()
                .map(UUID::toString)
                .map(n -> "'" + n + "'")
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return findBySourceColumnIds(idsStr);
    }

    @Select("SELECT * FROM db_foreign_key WHERE target_column_id IN (${columnIds})")
    List<DbForeignKey> findByTargetColumnIds(@Param("columnIds") String columnIds);

    default List<DbForeignKey> findByTargetColumnIdsList(List<UUID> columnIds) {
        if (columnIds == null || columnIds.isEmpty()) {
            return List.of();
        }
        String idsStr = columnIds.stream()
                .map(UUID::toString)
                .map(n -> "'" + n + "'")
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return findByTargetColumnIds(idsStr);
    }
}