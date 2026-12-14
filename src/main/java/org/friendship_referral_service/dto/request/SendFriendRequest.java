package org.friendship_referral_service.dto.request;

import java.util.UUID;

public record SendFriendRequest(UUID receiverId) {
}
