package io.github.qifan777.server.dataset.knowledge.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.UUID;

@Data
@TableName("glossary_knowledge")
public class GlossaryKnowledge {

    @TableId(type = IdType.ASSIGN_UUID)
    private UUID id;

    private String databaseId;

    private String term;

    private String description;

    private String synonyms;
}