package io.github.qifan777.server.dataset.scheme.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.UUID;

@Data
@TableName("db_foreign_key")
public class DbForeignKey {

    @TableId(type = IdType.ASSIGN_UUID)
    private UUID id;

    private UUID sourceColumnId;

    private UUID targetColumnId;
}