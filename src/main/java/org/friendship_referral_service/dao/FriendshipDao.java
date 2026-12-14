package org.friendship_referral_service.dao;

import java.time.Instant;
import java.util.UUID;

import org.friendship_referral_service.entity.FriendshipEntity;
import org.jdbi.v3.sqlobject.config.RegisterBeanMapper;
import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;
import org.jdbi.v3.sqlobject.transaction.Transaction;

@RegisterBeanMapper(FriendshipEntity.class)
public interface FriendshipDao {

    @SqlQuery("""
            SELECT EXISTS(
                SELECT 1 FROM friendship
                WHERE (user_id = :userId AND friend_id = :friendId)
                   OR (user_id = :friendId AND friend_id = :userId)
            )
            """)
    boolean areFriends(@Bind("userId") UUID userId, @Bind("friendId") UUID friendId);

    @SqlUpdate("""
            INSERT INTO friendship (id, user_id, friend_id, created_at)
            VALUES (:id, :userId, :friendId, :now)
            ON CONFLICT (user_id, friend_id) DO NOTHING
            """)
    void insertOneDirection(@Bind("id") UUID id, @Bind("userId") UUID userId,
                            @Bind("friendId") UUID friendId, @Bind("now") Instant now);

    @Transaction
    default void createBothDirections(UUID userId, UUID friendId) {
        Instant now = Instant.now();
        insertOneDirection(UUID.randomUUID(), userId, friendId, now);
        insertOneDirection(UUID.randomUUID(), friendId, userId, now);
    }
}
