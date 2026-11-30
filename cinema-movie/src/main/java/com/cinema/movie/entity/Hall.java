package com.cinema.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("hall")
public class Hall {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Integer rowCount;
    private Integer colCount;
    private LocalDateTime createdAt;
}
