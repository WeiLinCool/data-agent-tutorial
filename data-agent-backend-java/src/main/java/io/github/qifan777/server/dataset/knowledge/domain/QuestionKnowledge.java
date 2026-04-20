package io.github.qifan777.server.dataset.knowledge.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.UUID;

@Data
@TableName("question_knowledge")
public class QuestionKnowledge {

    @TableId(type = IdType.ASSIGN_UUID)
    private UUID id;

    private String databaseId;

    private String question;

    private String answer;
}