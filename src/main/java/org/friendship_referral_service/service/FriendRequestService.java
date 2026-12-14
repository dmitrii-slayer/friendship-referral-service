package org.friendship_referral_service.service;

import java.util.List;
import java.util.Locale;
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

        Optional<FriendshipRequestEntity> createdRequest =
                friendRequestDao.tryCreatePending(senderId, receiverId);
        if (createdRequest.isPresent()) {
            return createdRequest.get();
        }

        /*
         индекс не дал вставить - значит открытая заявка между этими пользователями уже есть.
         если она с таким же направлением - это повтор и должны вернуть 200 с тем же ID
         иначе - встречная заявка и должны вернуть 409
        */
        Optional<FriendshipRequestEntity> pendingSameDirection =
                friendRequestDao.findPending(senderId, receiverId);
        if (pendingSameDirection.isPresent()) {
            return pendingSameDirection.get();
        }
        throwIfReverseRequestExists(senderId, receiverId);
        throw new ConflictException("Friend request already exists");
    }

    public List<FriendshipRequestEntity> getIncomingRequests(UUID userId) {
        return friendRequestDao.findIncoming(userId);
    }

    public List<FriendshipRequestEntity> getOutgoingRequests(UUID userId) {
        return friendRequestDao.findOutgoing(userId);
    }

    public FriendshipRequestEntity acceptRequest(UUID currentUserId, UUID requestId) {
        return changeStatus(findRequestForReceiver(currentUserId, requestId),
                FriendshipRequestStatus.ACCEPTED);
    }

    public FriendshipRequestEntity rejectRequest(UUID currentUserId, UUID requestId) {
        return changeStatus(findRequestForReceiver(currentUserId, requestId),
                FriendshipRequestStatus.REJECTED);
    }

    public FriendshipRequestEntity cancelRequest(UUID currentUserId, UUID requestId) {
        return changeStatus(findRequestForSender(currentUserId, requestId),
                FriendshipRequestStatus.CANCELLED);
    }

    private FriendshipRequestEntity findRequestForReceiver(UUID currentUserId, UUID requestId) {
        FriendshipRequestEntity request = findRequest(requestId);
        if (!request.getReceiverId().equals(currentUserId)) {
            throw new ForbiddenException("Only receiver can accept or reject friend request");
        }
        return request;
    }

    private FriendshipRequestEntity findRequestForSender(UUID currentUserId, UUID requestId) {
        FriendshipRequestEntity request = findRequest(requestId);
        if (!request.getSenderId().equals(currentUserId)) {
            throw new ForbiddenException("Only sender can cancel friend request");
        }
        return request;
    }

    private FriendshipRequestEntity changeStatus(FriendshipRequestEntity request,
                                                 FriendshipRequestStatus newStatus) {
        if (request.getStatus() == newStatus) {
            return request;
        }
        if (request.getStatus() != FriendshipRequestStatus.PENDING) {
            throw new ConflictException("Friend request is already "
                    + request.getStatus().name().toLowerCase(Locale.ROOT));
        }

        return transactionRunner.run(() -> {
            if (friendRequestDao.updateStatus(request.getId(), newStatus) > 0
                    && newStatus == FriendshipRequestStatus.ACCEPTED) {
                friendshipDao.createBothDirections(request.getSenderId(), request.getReceiverId());
            }
            return findRequest(request.getId());
        });
    }

    private FriendshipRequestEntity findRequest(UUID requestId) {
        return friendRequestDao.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("Friend request not found: " + requestId));
    }

    private void throwIfReverseRequestExists(UUID senderId, UUID receiverId) {
        friendRequestDao.findPending(receiverId, senderId).ifPresent(request -> {
            throw new ConflictException(
                    "Receiver already sent a friend request: " + request.getId());
        });
    }
}
