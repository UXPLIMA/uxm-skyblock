package com.uxplima.uxmskyblock.rest.server;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.uxplima.uxmskyblock.core.application.event.OutboxEventConsumer;
import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;
import io.javalin.websocket.WsContext;

public final class LiveEventFeed implements OutboxEventConsumer {

    private static final Logger LOGGER = Logger.getLogger(LiveEventFeed.class.getName());

    private static final int MAX_VIEWERS = 64;

    private final Set<WsContext> viewers = ConcurrentHashMap.newKeySet();

    public boolean register(WsContext viewer) {
        Objects.requireNonNull(viewer, "viewer must not be null");
        if (viewers.size() >= MAX_VIEWERS) {
            return false;
        }
        viewers.add(viewer);
        return true;
    }

    public void unregister(WsContext viewer) {
        viewers.remove(viewer);
    }

    public int viewerCount() {
        return viewers.size();
    }

    public void closeAll() {
        for (WsContext viewer : viewers) {
            try {
                viewer.closeSession(1001, "The server is shutting down.");
            } catch (Exception e) {
                LOGGER.log(Level.FINE, "A viewer socket refused to close cleanly", e);
            }
        }
        viewers.clear();
    }

    @Override
    public void consume(OutboxEventRecord event) {
        Objects.requireNonNull(event, "event must not be null");
        if (viewers.isEmpty()) {
            return;
        }
        String frame = frameFor(event);
        for (WsContext viewer : viewers) {
            send(viewer, frame);
        }
    }

    public void send(WsContext viewer, String frame) {
        try {
            if (viewer.session.isOpen()) {
                viewer.send(frame);
            } else {
                viewers.remove(viewer);
            }
        } catch (Exception e) {
            viewers.remove(viewer);
            LOGGER.log(Level.FINE, "Dropped a viewer that would not take a frame", e);
        }
    }

    static String frameFor(OutboxEventRecord event) {
        JsonObject frame = new JsonObject();
        frame.addProperty("eventId", event.eventId().value().toString());
        frame.addProperty("type", event.eventType());
        frame.addProperty("aggregateId", event.aggregateId());
        frame.addProperty("occurredAt", event.createdAt().toString());
        try {
            frame.add("data", JsonParser.parseString(event.payload()));
        } catch (RuntimeException notJson) {
            frame.addProperty("data", event.payload());
        }
        return frame.toString();
    }

    static String helloFrame(String nodeId) {
        JsonObject frame = new JsonObject();
        frame.addProperty("type", "feed.connected");
        frame.addProperty("nodeId", nodeId);
        frame.addProperty("occurredAt", Instant.now().toString());
        return frame.toString();
    }
}
