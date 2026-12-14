package org.friendship_referral_service.dao;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.friendship_referral_service.entity.FriendshipRequestEntity;
import org.friendship_referral_service.entity.enums.FriendshipRequestStatus;
import org.jdbi.v3.sqlobject.config.RegisterBeanMapper;
import org.jdbi.v3.sqlobject.customizer.Bind;
import org.jdbi.v3.sqlobject.statement.SqlQuery;
import org.jdbi.v3.sqlobject.statement.SqlUpdate;

@RegisterBeanMapper(FriendshipRequestEntity.class)
public interface FriendRequestDao {

    @SqlQuery("SELECT * FROM friendship_request WHERE id = :id")
    Optional<FriendshipRequestEntity> findById(@Bind("id") UUID id);

    @SqlQuery("""
            SELECT * FROM friendship_request
            WHERE sender_id = :senderId AND receiver_id = :receiverId AND status = 'pending'
            """)
    Optional<FriendshipRequestEntity> findPending(@Bind("senderId") UUID senderId,
                                                  @Bind("receiverId") UUID receiverId);

    @SqlQuery("""
            SELECT * FROM friendship_request
            WHERE receiver_id = :userId AND status = 'pending'
            ORDER BY created_at DESC
            """)
    List<FriendshipRequestEntity> findIncoming(@Bind("userId") UUID userId);

    @SqlQuery("""
            SELECT * FROM friendship_request
            WHERE sender_id = :userId
            ORDER BY created_at DESC
            """)
    List<FriendshipRequestEntity> findOutgoing(@Bind("userId") UUID userId);

    @SqlQuery("""
            INSERT INTO friendship_request (id, sender_id, receiver_id, status, created_at, updated_at)
            VALUES (:id, :senderId, :receiverId, CAST('pending' AS friendship_request_status), :now, :now)
            ON CONFLICT DO NOTHING
            RETURNING *
            """)
    Optional<FriendshipRequestEntity> tryInsertPending(@Bind("id") UUID id,
                                                       @Bind("senderId") UUID senderId,
                                                       @Bind("receiverId") UUID receiverId,
                                                       @Bind("now") Instant now);

    @SqlUpdate("""
            UPDATE friendship_request
            SET status = CAST(:status AS friendship_request_status), updated_at = :now
            WHERE id = :id AND status = 'pending'
            """)
    int updateStatusIfPending(@Bind("id") UUID id, @Bind("status") String status, @Bind("now") Instant now);

    default Optional<FriendshipRequestEntity> tryCreatePending(UUID senderId, UUID receiverId) {
        return tryInsertPending(UUID.randomUUID(), senderId, receiverId, Instant.now());
    }

    default int updateStatus(UUID id, FriendshipRequestStatus status) {
        return updateStatusIfPending(id, status.name().toLowerCase(Locale.ROOT), Instant.now());
    }
}
