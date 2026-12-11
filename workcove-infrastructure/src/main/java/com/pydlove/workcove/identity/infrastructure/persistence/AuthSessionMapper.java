package com.pydlove.workcove.identity.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Delete;

import java.time.Instant;

@Mapper
public interface AuthSessionMapper {

    AuthSessionData findActive(
            @Param("tokenHash") String tokenHash,
            @Param("now") Instant now);

    int insert(AuthSessionData data);

    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    @Delete(
            """
            DELETE FROM auth_session
            WHERE user_id = #{userId}
              AND token_hash <> #{tokenHash}
            """)
    int deleteByUserIdExceptTokenHash(
            @Param("userId") long userId,
            @Param("tokenHash") String tokenHash);
}
