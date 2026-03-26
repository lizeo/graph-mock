package pl.ing.graph.mock.model;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EventItem {
    public String id;
    public String subject;
    public DateTimeTimeZone start;
    public DateTimeTimeZone end;
    public String bodyPreview;
    public ItemBody body;
    public boolean isAllDay;
    public boolean isCancelled;
    public String showAs;
    public String importance;
    public String sensitivity;
    public String eventType;
    public String meetingStatus;
    public boolean isOrganizer;
    public boolean responseRequested;
    public boolean allowNewTimeProposals;
    public boolean isReminderOn;
    public int reminderMinutesBeforeStart;
    public String webLink;
    public Location location;
    public ResponseStatus responseStatus;
    public String createdDateTime;
    public String lastModifiedDateTime;
    public Organizer organizer;
    public List<Attendee> attendees;

    public EventItem() {
    }

    public EventItem(String subject, OffsetDateTime start, OffsetDateTime end) {
        this.id = UUID.randomUUID().toString();
        this.subject = subject;
        this.bodyPreview = "Mock event";
        this.body = new ItemBody("Text", "Mock event body");
        this.start = new DateTimeTimeZone(start);
        this.end = new DateTimeTimeZone(end);
        this.isAllDay = false;
        this.isCancelled = false;
        this.showAs = "busy";
        this.importance = "normal";
        this.sensitivity = "normal";
        this.eventType = "singleInstance";
        this.meetingStatus = "busy";
        this.isOrganizer = true;
        this.responseRequested = true;
        this.allowNewTimeProposals = false;
        this.isReminderOn = true;
        this.reminderMinutesBeforeStart = 15;
        this.createdDateTime = OffsetDateTime.now().toString();
        this.lastModifiedDateTime = OffsetDateTime.now().toString();
        this.organizer = new Organizer(new EmailAddress("organizer@example.com", "Mock Organizer"));
        this.attendees = new ArrayList<>();
        this.webLink = "https://outlook.office365.com/owa/?itemid=" + this.id;
        this.location = new Location("Conference Room", "default", "private", "room1");
        this.responseStatus = new ResponseStatus("none", OffsetDateTime.now().toString());
    }

    public static class DateTimeTimeZone {
        public String dateTime;
        public String timeZone = "Europe/Warsaw";

        public DateTimeTimeZone() {
        }

        public DateTimeTimeZone(OffsetDateTime dt) {
            this.dateTime = dt.toString();
        }
    }
    
    public static class ItemBody {
        public String contentType;
        public String content;

        public ItemBody() {}

        public ItemBody(String contentType, String content) {
            this.contentType = contentType;
            this.content = content;
        }
    }

    public static class Organizer {
        public EmailAddress emailAddress;

        public Organizer() {}

        public Organizer(EmailAddress emailAddress) {
            this.emailAddress = emailAddress;
        }
    }

    public static class Attendee {
        public EmailAddress emailAddress;
        public String type = "required";
        public String status = "none";

        public Attendee() {}

        public Attendee(String address, String name) {
            this.emailAddress = new EmailAddress(address, name);
        }
    }

    public static class EmailAddress {
        public String name;
        public String address;

        public EmailAddress() {}

        public EmailAddress(String address, String name) {
            this.address = address;
            this.name = name;
        }
    }

    public static class Location {
        public String displayName;
        public String locationType;
        public String uniqueIdType;
        public String uniqueId;

        public Location() {}

        public Location(String displayName, String locationType, String uniqueIdType, String uniqueId) {
            this.displayName = displayName;
            this.locationType = locationType;
            this.uniqueIdType = uniqueIdType;
            this.uniqueId = uniqueId;
        }
    }

    public static class ResponseStatus {
        public String response;
        public String time;

        public ResponseStatus() {}

        public ResponseStatus(String response, String time) {
            this.response = response;
            this.time = time;
        }
    }
}
