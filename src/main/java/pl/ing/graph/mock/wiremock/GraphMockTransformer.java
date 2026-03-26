package pl.ing.graph.mock.wiremock;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.common.FileSource;
import com.github.tomakehurst.wiremock.extension.Parameters;
import com.github.tomakehurst.wiremock.extension.ResponseDefinitionTransformer;
import com.github.tomakehurst.wiremock.http.Request;
import com.github.tomakehurst.wiremock.http.ResponseDefinition;

import pl.ing.graph.mock.model.EventItem;
import pl.ing.graph.mock.model.UserProfile;
import pl.ing.graph.mock.storage.GraphMockStorage;

public class GraphMockTransformer extends ResponseDefinitionTransformer {
    private final GraphMockStorage storage;
    private final boolean respondJson;
    private final ObjectMapper mapper = new ObjectMapper();

    public GraphMockTransformer(GraphMockStorage storage, boolean respondJson) {
        super();
        this.storage = storage;
        this.respondJson = respondJson;
    }

    private String loadResponseFromFile(String fileName) {
        try {
            java.io.InputStream is = getClass().getClassLoader().getResourceAsStream("responses/" + fileName);
            if (is != null) {
                java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int length;
                while ((length = is.read(buffer)) != -1) {
                    baos.write(buffer, 0, length);
                }
                return new String(baos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            // ignore
        }
        return null;
    }

    @Override
    public ResponseDefinition transform(Request request, ResponseDefinition responseDefinition, FileSource fileSource, Parameters parameters) {
        String requestId = getRequestId(request);
        ResponseDefinition errorResponse = maybeErrorState(requestId);
        if (errorResponse != null) {
            return errorResponse;
        }

        try {
            URI uri = new URI(request.getUrl());
            String path = uri.getPath();
            String[] parts = path.split("/");

            if (parts.length >= 3 && "users".equals(parts[1])) {
                String userId = parts[2];

                if (parts.length == 5 && "calendar".equals(parts[3]) && "events".equals(parts[4]) && "GET".equals(request.getMethod().value())) {
                    return handleGetEvents(userId, uri.getQuery());
                }
                if (parts.length == 6 && "calendar".equals(parts[3]) && "events".equals(parts[4]) && "GET".equals(request.getMethod().value())) {
                    return handleGetEventById(userId, parts[5]);
                }
                if (parts.length == 4 && "calendar".equals(parts[3]) && "GET".equals(request.getMethod().value())) {
                    return handleGetCalendar(userId);
                }
                if (parts.length == 4 && "calendarView".equals(parts[3]) && "GET".equals(request.getMethod().value())) {
                    return handleGetCalendarView(userId, uri.getQuery());
                }
                if (parts.length == 4 && "events".equals(parts[3]) && "POST".equals(request.getMethod().value())) {
                    return handleCreateEvent(userId, request.getBodyAsString());
                }
                if (parts.length == 5 && "calendar".equals(parts[3]) && "getSchedule".equals(parts[4]) && "POST".equals(request.getMethod().value())) {
                    return handleGetSchedule(request.getBodyAsString());
                }
                if (parts.length == 6 && "events".equals(parts[3]) && "DELETE".equals(request.getMethod().value())) {
                    return handleDeleteEvent(userId, parts[5]);
                }
            }

            return notFound("Endpoint not found");
        } catch (Exception e) {
            return error(500, "Internal mock server error: " + e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "graph-mock-transformer";
    }

    @Override
    public boolean applyGlobally() {
        return true;
    }

    private String getRequestId(Request request) {
        String headerVal = request.getHeader("X-Request-Id");
        if (headerVal != null && !headerVal.isBlank()) {
            return headerVal;
        }
        try {
            String q = request.queryParameter("requestId").firstValue();
            if (q != null && !q.isBlank()) {
                return q;
            }
        } catch (IllegalStateException e) {
            // No requestId query param
        }
        return null;
    }

    private ResponseDefinition maybeErrorState(String requestId) {
        if (requestId == null) {
            return null;
        }
        switch (requestId) {
            case "ERROR_429": return error(429, "Too many requests");
            case "ERROR_403": return error(403, "Forbidden");
            case "ERROR_404": return error(404, "Resource not found");
            case "ERROR_409": return error(409, "Conflict");
            case "ERROR_412": return error(412, "Precondition failed");
            case "ERROR_500": return error(500, "Internal server error");
            case "ERROR_503": return error(503, "Service unavailable");
            case "ERROR_504": return error(504, "Gateway timeout");
            default: return null;
        }
    }

    private ResponseDefinition handleGetEvents(String userId, String query) {
        if (respondJson) {
            String json = loadResponseFromFile("getEvents.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(json).build();
            }
        }
        try {
            if (!storage.getUser(userId).isPresent()) {
                return notFound("User not found");
            }

            OffsetDateTime from = null;
            OffsetDateTime to = null;
            if (query != null) {
                for (String param : query.split("&")) {
                    if (param.startsWith("$filter=")) {
                        String filter = URI.create("http://x?" + param).getQuery().substring(8);
                        if (filter.contains("start/dateTime ge")) {
                            String value = extractQuoted(filter, "start/dateTime ge");
                            if (value != null) {
                                try { from = OffsetDateTime.parse(value); } catch (DateTimeParseException ignored) {}
                            }
                        }
                        if (filter.contains("end/dateTime gt")) {
                            String value = extractQuoted(filter, "end/dateTime gt");
                            if (value != null) {
                                try { to = OffsetDateTime.parse(value); } catch (DateTimeParseException ignored) {}
                            }
                        }
                    }
                }
            }

            List<EventItem> filtered = storage.getEvents(userId, from, to);
            ObjectNode root = mapper.createObjectNode();
            root.put("@odata.context", "https://graph.microsoft.com/v1.0/$metadata#users('" + userId + "')/calendar/events");
            root.set("value", mapper.valueToTree(filtered));
            return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(root.toString()).build();
        } catch (Exception e) {
            return error(500, "Failed to get events: " + e.getMessage());
        }
    }

    private ResponseDefinition handleGetEventById(String userId, String eventId) {
        if (respondJson) {
            String json = loadResponseFromFile("getEventById.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(json).build();
            }
        }
        if (!storage.getUser(userId).isPresent()) {
            return notFound("User not found");
        }
        return storage.getEvents(userId).stream()
                .filter(it -> it.id.equals(eventId))
                .findFirst()
                .map(event -> {
                    ObjectNode response = mapper.createObjectNode();
                    response.put("@odata.context", "https://graph.microsoft.com/v1.0/$metadata#users('" + userId + "')/events/$entity");
                    response.setAll(mapper.convertValue(event, ObjectNode.class));
                    return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(response.toString()).build();
                })
                .orElseGet(() -> notFound("Event not found"));
    }

    private ResponseDefinition handleGetCalendarView(String userId, String query) {
        if (respondJson) {
            String json = loadResponseFromFile("getCalendarView.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(json).build();
            }
        }
        if (!storage.getUser(userId).isPresent()) {
            return notFound("User not found");
        }

        AtomicReference<OffsetDateTime> startRef = new AtomicReference<>(null);
        AtomicReference<OffsetDateTime> endRef = new AtomicReference<>(null);
        if (query != null) {
            for (String param : query.split("&")) {
                if (param.startsWith("startDateTime=")) {
                    startRef.set(OffsetDateTime.parse(param.substring("startDateTime=".length())));
                } else if (param.startsWith("endDateTime=")) {
                    endRef.set(OffsetDateTime.parse(param.substring("endDateTime=".length())));
                }
            }
        }

        List<EventItem> events = storage.getEvents(userId).stream()
                .filter(ev -> {
                    OffsetDateTime st = OffsetDateTime.parse(ev.start.dateTime);
                    OffsetDateTime en = OffsetDateTime.parse(ev.end.dateTime);
                    OffsetDateTime start = startRef.get();
                    OffsetDateTime end = endRef.get();
                    boolean afterStart = start == null || !en.isBefore(start);
                    boolean beforeEnd = end == null || !st.isAfter(end);
                    return afterStart && beforeEnd;
                })
                .toList();

        ObjectNode root = mapper.createObjectNode();
        root.put("@odata.context", "https://graph.microsoft.com/v1.0/$metadata#users('" + userId + "')/calendarView");
        root.set("value", mapper.valueToTree(events));
        return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(root.toString()).build();
    }

    private ResponseDefinition handleGetCalendar(String userId) {
        if (respondJson) {
            String json = loadResponseFromFile("getCalendar.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(json).build();
            }
        }
        try {
        Optional<UserProfile> user = storage.getUser(userId);
        if (user.isEmpty()) {
            return notFound("User not found");
        }
        ObjectNode root = mapper.createObjectNode();
        root.put("@odata.context", "https://graph.microsoft.com/v1.0/$metadata#users('" + userId + "')/calendar");
        root.put("id", "AAMkAGI2" + userId);
        root.put("name", "Calendar");
        root.put("color", "auto");
        root.put("changeKey", "CK" + UUID.randomUUID());
        root.put("canShare", true);
        root.put("canViewPrivateItems", false);
        root.put("isDefaultCalendar", true);
        root.put("isTallyingResponses", true);
        ObjectNode owner = root.putObject("owner");
        ObjectNode email = owner.putObject("emailAddress");
        email.put("name", user.get().displayName);
        email.put("address", user.get().email);
        ObjectNode wh = root.putObject("workingHours");
        wh.putArray("daysOfWeek").add("monday").add("tuesday").add("wednesday").add("thursday").add("friday");
        wh.put("startTime", "08:00:00");
        wh.put("endTime", "16:00:00");
        ObjectNode tz = wh.putObject("timeZone");
        tz.put("name", "Europe/Warsaw");
        return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(root.toString()).build();
        } catch (Exception e) {
            return error(500, "Failed to get calendar: " + e.getMessage());
        }
    }

    private ResponseDefinition handleCreateEvent(String userId, String body) {
        if (respondJson) {
            String json = loadResponseFromFile("createEvent.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(201).withHeader("Content-Type", "application/json").withBody(json).build();
            }
        }
        try {
        if (body == null || body.isBlank()) {
            return error(400, "Missing body");
        }
        if (storage.getUser(userId).isEmpty()) {
            storage.getUser(userId); // no-op optional, maybe ensure user exists in storage if needed
            storage.createEvent(userId, new EventItem("Autocreated event", OffsetDateTime.now(), OffsetDateTime.now().plusHours(1)));
        }

        EventItem data = mapper.readValue(body, EventItem.class);
        if (data.id == null || data.id.isBlank()) {
            data.id = UUID.randomUUID().toString();
        }
        if (data.start == null || data.end == null) {
            return error(400, "Invalid event date");
        }
        data.createdDateTime = OffsetDateTime.now().toString();
        data.lastModifiedDateTime = data.createdDateTime;
        if (data.organizer == null) {
            UserProfile up = storage.getUser(userId).orElse(new UserProfile(userId, userId + "@example.com", "Unknown user"));
            data.organizer = new EventItem.Organizer(new EventItem.EmailAddress(up.email, up.displayName));
        }

        storage.createEvent(userId, data);
            ObjectNode response = mapper.createObjectNode();
            response.put("@odata.context", "https://graph.microsoft.com/v1.0/$metadata#users('" + userId + "')/events/$entity");
            ObjectNode eventNode = mapper.convertValue(data, ObjectNode.class);
            response.setAll(eventNode);
            return ResponseDefinitionBuilder.responseDefinition().withStatus(201).withHeader("Content-Type", "application/json").withBody(response.toString()).build();
        } catch (Exception e) {
            return error(500, "Failed to create event: " + e.getMessage());
        }
    }

    private ResponseDefinition handleGetSchedule(String body) {
        if (respondJson) {
            String json = loadResponseFromFile("getSchedule.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(json).build();
            }
        }
        try {
        if (body == null || body.isBlank()) {
            return error(400, "Missing body");
        }

        JsonNode root = mapper.readTree(body);
        ArrayNode schedules = mapper.createArrayNode();
        ArrayNode inputSchedules = (ArrayNode) root.path("schedules");
        if (inputSchedules == null) {
            return error(400, "Missing schedules");
        }

        for (JsonNode sidNode : inputSchedules) {
            String scheduleId = sidNode.asText();
            ObjectNode sItem = schedules.addObject();
            sItem.put("scheduleId", scheduleId);
            sItem.put("availabilityView", scheduleId.equals("user2") ? "0000000000000000" : "0000111100000000");
            ObjectNode wh = sItem.putObject("workingHours");
            wh.putArray("daysOfWeek").add("monday").add("tuesday").add("wednesday").add("thursday").add("friday");
            wh.put("startTime", "08:00:00");
            wh.put("endTime", "16:00:00");
            ObjectNode tz2 = wh.putObject("timeZone");
            tz2.put("name", "Europe/Warsaw");
            sItem.putNull("error");
            ArrayNode items = sItem.putArray("scheduleItems");
            if (storage.getUser(scheduleId).isPresent() && !scheduleId.equals("user2")) {
                EventItem e = new EventItem("Busy period", OffsetDateTime.parse("2026-03-24T09:00:00+01:00"), OffsetDateTime.parse("2026-03-24T10:00:00+01:00"));
                ObjectNode si = mapper.createObjectNode();
                si.set("start", mapper.valueToTree(e.start));
                si.set("end", mapper.valueToTree(e.end));
                si.put("status", "busy");
                si.put("isPrivate", false);
                items.add(si);
            }
        }

        ObjectNode response = mapper.createObjectNode();
        response.set("value", schedules);
        response.put("@odata.context", "https://graph.microsoft.com/v1.0/$metadata#scheduleInformationCollection");

        return ResponseDefinitionBuilder.responseDefinition().withStatus(200).withHeader("Content-Type", "application/json").withBody(response.toString()).build();
        } catch (Exception e) {
            return error(500, "Failed to get schedule: " + e.getMessage());
        }
    }

    private ResponseDefinition handleDeleteEvent(String userId, String eventId) {
        if (respondJson) {
            String json = loadResponseFromFile("deleteEvent.json");
            if (json != null) {
                return ResponseDefinitionBuilder.responseDefinition().withStatus(204).withBody(json).build();
            }
        }
        try {
        if (storage.getUser(userId).isEmpty()) {
            return notFound("User not found");
        }
        boolean removed = storage.deleteEvent(userId, eventId);
        return removed ? ResponseDefinitionBuilder.responseDefinition().withStatus(204).build() : notFound("Event not found");
        } catch (Exception e) {
            return error(500, "Failed to delete event: " + e.getMessage());
        }
    }

    private ResponseDefinition notFound(String message) {
        return error(404, message);
    }

    private ResponseDefinition error(int status, String message) {
        ObjectNode error = mapper.createObjectNode();
        ObjectNode details = error.putObject("error");
        String code;
        switch (status) {
            case 400: code = "Request_BadRequest"; break;
            case 403: code = "Request_Forbidden"; break;
            case 404: code = "Request_ResourceNotFound"; break;
            case 409: code = "Request_Conflict"; break;
            case 412: code = "Request_PreconditionFailed"; break;
            case 429: code = "Request_TooManyRequests"; break;
            case 500: code = "Request_InternalServerError"; break;
            case 503: code = "Request_ServiceUnavailable"; break;
            case 504: code = "Request_GatewayTimeout"; break;
            default: code = "Request_Unknown"; break;
        }
        details.put("code", code);
        details.put("message", message);
        details.putObject("innerError").put("date","" + OffsetDateTime.now()).put("request-id", "mock");
        return ResponseDefinitionBuilder.responseDefinition().withStatus(status).withHeader("Content-Type", "application/json").withBody(error.toString()).build();
    }

    private String extractQuoted(String filter, String prefix) {
        int idx = filter.indexOf(prefix);
        if (idx < 0) return null;
        int firstQuote = filter.indexOf('"', idx + prefix.length());
        if (firstQuote < 0) return null;
        int secondQuote = filter.indexOf('"', firstQuote + 1);
        if (secondQuote < 0) return null;
        return filter.substring(firstQuote + 1, secondQuote);
    }
}
