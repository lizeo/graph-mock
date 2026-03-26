package pl.ing.graph.mock.storage;

import pl.ing.graph.mock.model.EventItem;
import pl.ing.graph.mock.model.UserProfile;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class GraphMockStorage {
    private final boolean mutable;
    private final Map<String, UserProfile> users = new ConcurrentHashMap<>();
    private final Map<String, List<EventItem>> eventsByUser = new ConcurrentHashMap<>();

    public GraphMockStorage(boolean mutable) {
        this.mutable = mutable;
        initUsers();
        initEvents();
    }

    private void initUsers() {
        users.put("user1", new UserProfile("user1", "user1@example.com", "User One"));
        users.put("user2", new UserProfile("user2", "user2@example.com", "User Two"));
        users.put("user3", new UserProfile("user3", "user3@example.com", "User Three"));
    }

    private void initEvents() {
        addEvent("user1", new EventItem("Daily standup", OffsetDateTime.parse("2026-03-23T09:00:00+01:00"), OffsetDateTime.parse("2026-03-23T09:30:00+01:00")));
        addEvent("user1", new EventItem("Code review", OffsetDateTime.parse("2026-03-23T10:00:00+01:00"), OffsetDateTime.parse("2026-03-23T11:00:00+01:00")));

        // user2: empty schedule scenario
        eventsByUser.put("user2", new ArrayList<>());

        // user3: weekend (OOF) scenario
        addEvent("user3", new EventItem("Weekend retreat", OffsetDateTime.parse("2026-03-28T10:00:00+01:00"), OffsetDateTime.parse("2026-03-28T14:00:00+01:00")));
    }

    private void addEvent(String userId, EventItem event) {
        eventsByUser.computeIfAbsent(userId, it -> Collections.synchronizedList(new ArrayList<>())).add(event);
    }

    public Optional<UserProfile> getUser(String userId) {
        return Optional.ofNullable(users.get(userId));
    }

    public List<EventItem> getEvents(String userId) {
        return eventsByUser.getOrDefault(userId, Collections.emptyList());
    }

    public List<EventItem> getEvents(String userId, OffsetDateTime from, OffsetDateTime to) {
        return getEvents(userId).stream()
                .filter(ev -> {
                    OffsetDateTime st = OffsetDateTime.parse(ev.start.dateTime);
                    OffsetDateTime en = OffsetDateTime.parse(ev.end.dateTime);
                    return (from == null || !en.isBefore(from)) && (to == null || !st.isAfter(to));
                })
                .collect(Collectors.toList());
    }

    public EventItem createEvent(String userId, EventItem event) {
        if (!mutable) {
            return event;
        }
        if (!users.containsKey(userId)) {
            users.put(userId, new UserProfile(userId, userId + "@example.com", "Unknown user"));
        }
        eventsByUser.computeIfAbsent(userId, it -> Collections.synchronizedList(new ArrayList<>())).add(event);
        return event;
    }

    public boolean deleteEvent(String userId, String eventId) {
        if (!mutable) {
            return false;
        }
        List<EventItem> evs = eventsByUser.get(userId);
        if (evs == null) {
            return false;
        }
        return evs.removeIf(e -> e.id.equals(eventId));
    }

    public boolean isMutable() {
        return mutable;
    }
}
