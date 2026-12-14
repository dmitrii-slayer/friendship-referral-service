package org.friendship_referral_service.dto.response;

import java.util.List;

import org.friendship_referral_service.entity.FriendshipRequestEntity;

public record FriendRequestListResponse(List<FriendRequestResponse> requests) {

    public static FriendRequestListResponse of(List<FriendshipRequestEntity> requests) {
        return new FriendRequestListResponse(
                requests.stream().map(FriendRequestResponse::of).toList());
    }
}
