package io.github.qifan777.server.dataset.scheme.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.UUID;

@Data
@TableName("db_column")
public class DbColumn {

    @TableId(type = IdType.ASSIGN_UUID)
    private UUID id;

    private String name;

    private String type;

    private String description;

    private Boolean isPrimaryKey;

    private UUID tableId;

    @TableField(exist = false)
    private DbTable dbTable;
}