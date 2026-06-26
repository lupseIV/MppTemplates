package mpp.server.service.dto;

/**
 * Generic WebSocket event broadcast to all clients via /topic/updates.
 *
 * @param <T> the DTO type carried by the event (e.g. ParticipantDto, RideDto)
 *
 * Usage in controller:
 *   eventService.broadcast(new Event<>(EventType.CREATED, savedDto));
 *   eventService.broadcast(new Event<>(EventType.DELETED, id, null));
 */
public class Event<T> {

    private EventType type;
    private String id;    // optional — useful for DELETE where payload may be null
    private T data;

    public Event() {}

    public Event(EventType type, T data) {
        this.type = type;
        this.data = data;
    }

    public Event(EventType type, String id, T data) {
        this.type = type;
        this.id = id;
        this.data = data;
    }

    public EventType getType() { return type; }
    public void setType(EventType type) { this.type = type; }
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public T getData() { return data; }
    public void setData(T data) { this.data = data; }
}
