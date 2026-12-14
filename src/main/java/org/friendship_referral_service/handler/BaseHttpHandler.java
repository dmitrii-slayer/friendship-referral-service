package org.friendship_referral_service.handler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.UUID;

import org.friendship_referral_service.dao.UserDao;
import org.friendship_referral_service.exception.BadRequestException;
import org.friendship_referral_service.exception.ConflictException;
import org.friendship_referral_service.exception.EndpointNotFoundException;
import org.friendship_referral_service.exception.EntityNotFoundException;
import org.friendship_referral_service.exception.ForbiddenException;
import org.friendship_referral_service.exception.UnauthorizedException;
import org.friendship_referral_service.exception.UserAlreadyExistsException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public abstract class BaseHttpHandler implements HttpHandler {

    protected static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);


    private final UserDao userDao;

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            handleRequest(exchange);
        } catch (UnauthorizedException e) {
            sendError(exchange, 401, e.getMessage());
        } catch (ForbiddenException e) {
            sendError(exchange, 403, e.getMessage());
        } catch (EntityNotFoundException | EndpointNotFoundException e) {
            sendError(exchange, 404, e.getMessage());
        } catch (ConflictException | UserAlreadyExistsException e) {
            sendError(exchange, 409, e.getMessage());
        } catch (BadRequestException | IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());
        } catch (JsonProcessingException e) {
            log.warn("Malformed request body: {}", e.getOriginalMessage());
            sendError(exchange, 400, "Malformed request body");
        } catch (Exception e) {
            log.error("Unhandled error", e);
            sendError(exchange, 500, "Internal server error");
        }
    }

    protected abstract void handleRequest(HttpExchange exchange) throws Exception;

    protected <T> T readBody(HttpExchange exchange, Class<T> clazz) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            byte[] bytes = is.readAllBytes();
            if (bytes.length == 0) {
                throw new BadRequestException("Request body is empty");
            }
            return MAPPER.readValue(bytes, clazz);
        }
    }

    protected void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] response = MAPPER.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }

    protected void sendEmpty(HttpExchange exchange, int status) throws IOException {
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, Map.of("error", message));
    }

    protected UUID requireAuthenticatedUser(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("X-User-Id");
        if (header == null || header.isBlank()) {
            throw new UnauthorizedException("Missing X-User-Id header");
        }
        UUID userId;
        try {
            userId = UUID.fromString(header.trim());
        } catch (IllegalArgumentException e) {
            throw new UnauthorizedException("Invalid X-User-Id format");
        }
        if (userDao.findById(userId).isEmpty()) {
            throw new UnauthorizedException("User not found for X-User-Id");
        }
        return userId;
    }

    protected String extractQueryParam(HttpExchange exchange, String key) {
        String query = exchange.getRequestURI().getQuery();
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String param : query.split("&")) {
            String[] pair = param.split("=", 2);
            if (pair.length == 2 && pair[0].equals(key)) {
                return pair[1];
            }
        }
        return null;
    }


}
