package com.ridehailing.notification;

import com.ridehailing.model.user.User;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NotificationLog {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private final Map<String, List<String>> logsByUserId = new HashMap<>();

    public void record(LocalDateTime time, String channel, User recipient, RideEvent event, String message) {
        String entry = String.format("[%s] [%s] [%s] %s",
                time.format(FORMATTER), channel, event, message);
        logsByUserId.computeIfAbsent(recipient.getId(), k -> new ArrayList<>()).add(entry);
    }

    public List<String> getMessagesFor(User user) {
        return Collections.unmodifiableList(logsByUserId.getOrDefault(user.getId(), List.of()));
    }

    public void printForUser(User user) {
        System.out.println("--- Notifications for " + user.getName() + " (" + user.getId() + ") ---");
        List<String> messages = getMessagesFor(user);
        if (messages.isEmpty()) {
            System.out.println("  (No notifications)");
        } else {
            for (String msg : messages) {
                System.out.println("  " + msg);
            }
        }
    }
}
