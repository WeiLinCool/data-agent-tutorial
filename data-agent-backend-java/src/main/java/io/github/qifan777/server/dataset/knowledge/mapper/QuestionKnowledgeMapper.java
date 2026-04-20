package io.github.qifan777.server.dataset.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.github.qifan777.server.dataset.knowledge.domain.QuestionKnowledge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.UUID;

@Mapper
public interface QuestionKnowledgeMapper extends BaseMapper<QuestionKnowledge> {

    @Select("SELECT * FROM question_knowledge WHERE database_id = #{databaseId}")
    List<QuestionKnowledge> findByDatabaseId(@Param("databaseId") String databaseId);

    @Select("SELECT * FROM question_knowledge WHERE id IN (${ids})")
    List<QuestionKnowledge> findByIds(@Param("ids") String ids);

    default List<QuestionKnowledge> findByIdsList(List<UUID> ids) {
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