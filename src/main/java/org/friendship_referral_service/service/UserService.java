package org.friendship_referral_service.service;

import java.util.List;
import java.util.UUID;

import org.friendship_referral_service.dao.UserDao;
import org.friendship_referral_service.entity.UserEntity;
import org.friendship_referral_service.exception.BadRequestException;
import org.friendship_referral_service.exception.EntityNotFoundException;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@AllArgsConstructor
public class UserService {
    private UserDao userDao;

    public UserEntity registration(String login, String referralCode) {
        if (login == null || login.isBlank()) {
            throw new BadRequestException("Login must not be blank");
        }
        return userDao.registerInTransaction(login, referralCode);
    }

    public String getReferralCode(UUID userId) {
        return userDao.findById(userId)
                .map(UserEntity::getReferralCode)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    public List<UserEntity> getInvitedUsers(UUID userId) {
        return userDao.findInvitedBy(userId);
    }

}
