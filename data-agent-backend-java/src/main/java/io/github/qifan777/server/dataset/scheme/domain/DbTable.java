package io.github.qifan777.server.dataset.scheme.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@TableName("db_table")
public class DbTable {

    @TableId(type = IdType.ASSIGN_UUID)
    private UUID id;

    private String name;

    private String description;

    private String databaseId;

    @TableField(exist = false)
    private List<DbColumn> columns;
}