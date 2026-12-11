package com.ridehailing.service;

import com.ridehailing.model.user.Captain;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class CaptainService {
    private final Map<String, Captain> captains = new LinkedHashMap<>();

    public void register(Captain captain) {
        Objects.requireNonNull(captain, "Captain cannot be null");
        captains.put(captain.getId(), captain);
    }

    public Captain getById(String id) {
        Captain c = captains.get(id);
        if (c == null) {
            throw new IllegalArgumentException("Captain not found: " + id);
        }
        return c;
    }

    public Collection<Captain> getAll() {
        return Collections.unmodifiableCollection(captains.values());
    }
}
