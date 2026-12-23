package com.example.xiper.user.mapper;

import com.example.xiper.user.domain.User;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** app_user 테이블. SQL 은 resources/mapper/UserMapper.xml. */
@Mapper
public interface UserMapper {

    /** 이름·ID·부서 부분 일치. 사용 중인 사용자만, 이름 순. */
    List<User> search(@Param("keyword") String keyword, @Param("limit") int limit);
}
