package org.friendship_referral_service.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.friendship_referral_service.config.TransactionRunner;
import org.friendship_referral_service.dao.FriendRequestDao;
import org.friendship_referral_service.dao.FriendshipDao;
import org.friendship_referral_service.dao.UserDao;
import org.friendship_referral_service.entity.FriendshipRequestEntity;
import org.friendship_referral_service.entity.enums.FriendshipRequestStatus;
import org.friendship_referral_service.exception.BadRequestException;
import org.friendship_referral_service.exception.ConflictException;
import org.friendship_referral_service.exception.EntityNotFoundException;
import org.friendship_referral_service.exception.ForbiddenException;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class FriendRequestService {

    private final TransactionRunner transactionRunner;
    private final FriendRequestDao friendRequestDao;
    private final FriendshipDao friendshipDao;
    private final UserDao userDao;

    public FriendshipRequestEntity createFriendRequest(UUID senderId, UUID receiverId) {
        if (senderId.equals(receiverId)) {
            throw new BadRequestException("Cannot send friend request to yourself");
        }
        if (userDao.findById(receiverId).isEmpty()) {
            throw new EntityNotFoundException("User not found: " + receiverId);
        }
        if (friendshipDao.areFriends(senderId, receiverId)) {
            throw new ConflictException("Users are already friends");
        }

        FriendshipRequestEntity requestFromReceiver = friendRequestDao
                .findPending(receiverId, senderId).orElse(null);
        if (requestFromReceiver != null) {
            throw new ConflictException(
                    "Receiver already sent a friend request: " + requestFromReceiver.getId());
        }

        FriendshipRequestEntity alreadyPending = friendRequestDao
                .findPending(senderId, receiverId).orElse(null);
        if (alreadyPending != null) {
            return alreadyPending;
        }

        Optional<FriendshipRequestEntity> createdRequest =
                friendRequestDao.tryCreatePending(senderId, receiverId);
        if (createdRequest.isPresent()) {
            return createdRequest.get();
        }

        /*
         индекс не дал вставить: значит открытая заявка между этими пользователями уже есть.
         своё направление - это повтор и должны вернуть 200 с тем же ID
         иначе - встречная заявка и должны вернуть 409
        */
        FriendshipRequestEntity pendingSameDirection = friendRequestDao
                .findPending(senderId, receiverId).orElse(null);
        if (pendingSameDirection != null) {
            return pendingSameDirection;
        }

        FriendshipRequestEntity pendingOppositeDirection = friendRequestDao
                .findPending(receiverId, senderId).orElse(null);
        if (pendingOppositeDirection != null) {
            throw new ConflictException(
                    "Receiver already sent a friend request: " + pendingOppositeDirection.getId());
        }

        throw new ConflictException("Friend request already exists");
    }

    public List<FriendshipRequestEntity> getIncomingRequests(UUID userId) {
        return friendRequestDao.findIncoming(userId);
    }

    public List<FriendshipRequestEntity> getOutgoingRequests(UUID userId) {
        return friendRequestDao.findOutgoing(userId);
    }

    public FriendshipRequestEntity acceptRequest(UUID currentUserId, UUID requestId) {
        FriendshipRequestEntity request = findRequest(requestId);
        if (!request.getReceiverId().equals(currentUserId)) {
            throw new ForbiddenException("Only receiver can accept friend request");
        }
        if (request.getStatus() == FriendshipRequestStatus.ACCEPTED) {
            return request;
        }
        if (request.getStatus() != FriendshipRequestStatus.PENDING) {
            throw new ConflictException("Friend request already rejected or cancelled");
        }

        return transactionRunner.run(() -> {
            int updatedRows = friendRequestDao.updateStatus(requestId, FriendshipRequestStatus.ACCEPTED);
            if (updatedRows > 0) {
                friendshipDao.createBothDirections(request.getSenderId(), request.getReceiverId());
            }
            return findRequest(requestId);
        });
    }

    public FriendshipRequestEntity rejectRequest(UUID currentUserId, UUID requestId) {
        FriendshipRequestEntity request = findRequest(requestId);
        if (!request.getReceiverId().equals(currentUserId)) {
            throw new ForbiddenException("Only receiver can reject friend request");
        }
        if (request.getStatus() == FriendshipRequestStatus.REJECTED) {
            return request;
        }
        if (request.getStatus() != FriendshipRequestStatus.PENDING) {
            throw new ConflictException("Friend request already accepted or cancelled");
        }

        friendRequestDao.updateStatus(requestId, FriendshipRequestStatus.REJECTED);
        return findRequest(requestId);
    }

    public FriendshipRequestEntity cancelRequest(UUID currentUserId, UUID requestId) {
        FriendshipRequestEntity request = findRequest(requestId);
        if (!request.getSenderId().equals(currentUserId)) {
            throw new ForbiddenException("Only sender can cancel friend request");
        }
        if (request.getStatus() == FriendshipRequestStatus.CANCELLED) {
            return request;
        }
        if (request.getStatus() != FriendshipRequestStatus.PENDING) {
            throw new ConflictException("Friend request already accepted or rejected");
        }

        friendRequestDao.updateStatus(requestId, FriendshipRequestStatus.CANCELLED);
        return findRequest(requestId);
    }

    private FriendshipRequestEntity findRequest(UUID requestId) {
        return friendRequestDao.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("Friend request not found: " + requestId));
    }
}
