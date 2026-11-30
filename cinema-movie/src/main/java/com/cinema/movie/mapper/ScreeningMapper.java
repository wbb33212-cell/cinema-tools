package com.cinema.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.movie.entity.Screening;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ScreeningMapper extends BaseMapper<Screening> {
}
