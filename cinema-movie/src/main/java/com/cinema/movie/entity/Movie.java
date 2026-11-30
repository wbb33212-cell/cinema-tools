package com.cinema.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("movie")
public class Movie {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String posterUrl;
    private Integer durationMin;
    private String description;
    private LocalDate releaseDate;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
