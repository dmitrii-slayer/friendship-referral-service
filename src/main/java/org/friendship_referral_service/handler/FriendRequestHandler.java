package org.friendship_referral_service.handler;

import java.io.IOException;
import java.util.UUID;

import org.friendship_referral_service.dao.UserDao;
import org.friendship_referral_service.dto.request.SendFriendRequest;
import org.friendship_referral_service.dto.response.FriendRequestListResponse;
import org.friendship_referral_service.dto.response.FriendRequestResponse;
import org.friendship_referral_service.entity.FriendshipRequestEntity;
import org.friendship_referral_service.exception.BadRequestException;
import org.friendship_referral_service.exception.EndpointNotFoundException;
import org.friendship_referral_service.service.FriendRequestService;

import com.sun.net.httpserver.HttpExchange;

public class FriendRequestHandler extends BaseHttpHandler {

    private static final String BASE_PATH = "/friend-requests";

    private final FriendRequestService friendRequestService;

    public FriendRequestHandler(UserDao userDao, FriendRequestService friendRequestService) {
        super(userDao);
        this.friendRequestService = friendRequestService;
    }

    @Override
    protected void handleRequest(HttpExchange exchange) throws Exception {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if (method.equals("GET") && path.equals(BASE_PATH + "/incoming")) {
            handleIncomingRequests(exchange);
            return;
        }
        if (method.equals("GET") && path.equals(BASE_PATH + "/outgoing")) {
            handleOutgoingRequests(exchange);
            return;
        }
        if (method.equals("POST") && path.equals(BASE_PATH)) {
            handleCreateFriendRequest(exchange);
            return;
        }

        // POST /friend-requests/{requestId}/accept | reject | cancel
        String[] pathParts = path.split("/");
        boolean isSingleRequestAction = pathParts.length == 4
                && pathParts[1].equals("friend-requests")
                && method.equals("POST");
        if (isSingleRequestAction) {
            UUID currentUserId = requireAuthenticatedUser(exchange);
            UUID requestId = parseRequestId(pathParts[2]);
            switch (pathParts[3]) {
                case "accept" -> handleAcceptRequest(exchange, currentUserId, requestId);
                case "reject" -> handleRejectRequest(exchange, currentUserId, requestId);
                case "cancel" -> handleCancelRequest(exchange, currentUserId, requestId);
                default -> throw new EndpointNotFoundException("Endpoint not found: " + method + " " + path);
            }
            return;
        }

        throw new EndpointNotFoundException("Endpoint not found: " + method + " " + path);
    }

    private void handleCreateFriendRequest(HttpExchange exchange) throws IOException {
        UUID currentUserId = requireAuthenticatedUser(exchange);
        SendFriendRequest requestBody = readBody(exchange, SendFriendRequest.class);
        if (requestBody == null || requestBody.receiverId() == null) {
            throw new BadRequestException("receiverId is required");
        }

        FriendshipRequestEntity friendRequest =
                friendRequestService.createFriendRequest(currentUserId, requestBody.receiverId());
        sendJson(exchange, 200, FriendRequestResponse.of(friendRequest));
    }

    private void handleIncomingRequests(HttpExchange exchange) throws IOException {
        UUID currentUserId = requireAuthenticatedUser(exchange);
        sendJson(exchange, 200, FriendRequestListResponse.of(
                friendRequestService.getIncomingRequests(currentUserId)));
    }

    private void handleOutgoingRequests(HttpExchange exchange) throws IOException {
        UUID currentUserId = requireAuthenticatedUser(exchange);
        sendJson(exchange, 200, FriendRequestListResponse.of(
                friendRequestService.getOutgoingRequests(currentUserId)));
    }

    private void handleAcceptRequest(HttpExchange exchange, UUID currentUserId, UUID requestId)
            throws IOException {
        sendJson(exchange, 200, FriendRequestResponse.of(
                friendRequestService.acceptRequest(currentUserId, requestId)));
    }

    private void handleRejectRequest(HttpExchange exchange, UUID currentUserId, UUID requestId)
            throws IOException {
        sendJson(exchange, 200, FriendRequestResponse.of(
                friendRequestService.rejectRequest(currentUserId, requestId)));
    }

    private void handleCancelRequest(HttpExchange exchange, UUID currentUserId, UUID requestId)
            throws IOException {
        sendJson(exchange, 200, FriendRequestResponse.of(
                friendRequestService.cancelRequest(currentUserId, requestId)));
    }

    private UUID parseRequestId(String rawRequestId) {
        try {
            return UUID.fromString(rawRequestId);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid request id: " + rawRequestId);
        }
    }
}
