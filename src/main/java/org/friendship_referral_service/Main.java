package org.friendship_referral_service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.friendship_referral_service.config.DatabaseConfig;
import org.friendship_referral_service.config.JdbiTransactionRunner;
import org.friendship_referral_service.dao.FriendRequestDao;
import org.friendship_referral_service.dao.FriendshipDao;
import org.friendship_referral_service.dao.UserDao;
import org.friendship_referral_service.handler.FriendRequestHandler;
import org.friendship_referral_service.handler.UserHandler;
import org.friendship_referral_service.service.FriendRequestService;
import org.friendship_referral_service.service.UserService;
import org.jdbi.v3.core.Jdbi;

import com.sun.net.httpserver.HttpServer;

public class Main {
    public static void main(String[] args) throws IOException {
        Jdbi jdbi = DatabaseConfig.createJdbi();
        UserDao userDao = jdbi.onDemand(UserDao.class);
        FriendRequestDao friendRequestDao = jdbi.onDemand(FriendRequestDao.class);
        FriendshipDao friendshipDao = jdbi.onDemand(FriendshipDao.class);

        UserService userService = new UserService(userDao);
        FriendRequestService friendRequestService = new FriendRequestService(
                new JdbiTransactionRunner(jdbi), friendRequestDao, friendshipDao, userDao);

        UserHandler userHandler = new UserHandler(userDao, userService);
        FriendRequestHandler friendRequestHandler =
                new FriendRequestHandler(userDao, friendRequestService);

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/register", userHandler);
        server.createContext("/join", userHandler);
        server.createContext("/code", userHandler);
        server.createContext("/referrals", userHandler);
        server.createContext("/friend-requests", friendRequestHandler);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(10));

        server.createContext("/health", exchange -> {
            byte[] resp = "{\"status\":\"UP\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });

        server.start();
        System.out.println("Server started on port 8080");
    }
}
