package com.cinema.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.notification.entity.Notification;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {

    @Insert("INSERT IGNORE INTO notification(event_id, user_id, type, title, content, read_flag) "
            + "VALUES(#{eventId}, #{userId}, #{type}, #{title}, #{content}, 0)")
    int insertIgnore(@Param("eventId") String eventId,
                     @Param("userId") Long userId,
                     @Param("type") String type,
                     @Param("title") String title,
                     @Param("content") String content);

    @Select("SELECT * FROM notification WHERE user_id = #{userId} ORDER BY id DESC LIMIT #{offset}, #{size}")
    List<Notification> pageByUser(@Param("userId") Long userId,
                                  @Param("offset") int offset,
                                  @Param("size") int size);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId}")
    long countByUser(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND read_flag = 0")
    long countUnread(@Param("userId") Long userId);

    @Update("UPDATE notification SET read_flag = 1 WHERE id = #{id} AND user_id = #{userId}")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE notification SET read_flag = 1 WHERE user_id = #{userId} AND read_flag = 0")
    int markAllRead(@Param("userId") Long userId);
}
