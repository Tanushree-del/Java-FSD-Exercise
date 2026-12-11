package com.ridehailing.notification;

import com.ridehailing.model.user.User;
import com.ridehailing.time.SimulatedClock;
import java.util.Objects;
import java.util.Set;

public class WhatsAppNotifier implements Notifier {
    private static final Set<RideEvent> WHATSAPP_EVENTS = Set.of(
            RideEvent.CAPTAIN_ASSIGNED,
            RideEvent.CAPTAIN_ARRIVED,
            RideEvent.RIDE_COMPLETED,
            RideEvent.PAYMENT_SUCCESS
    );

    private final NotificationLog log;
    private final SimulatedClock clock;

    public WhatsAppNotifier(NotificationLog log, SimulatedClock clock) {
        this.log = Objects.requireNonNull(log);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public boolean handles(RideEvent event) {
        return WHATSAPP_EVENTS.contains(event);
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        if (handles(event)) {
            log.record(clock.now(), "WHATSAPP", recipient, event, message);
        }
    }
}
