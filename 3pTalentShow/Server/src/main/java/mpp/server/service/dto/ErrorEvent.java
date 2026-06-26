package mpp.server.service.dto;

public class ErrorEvent {

    private String type;
    private String message;

    public ErrorEvent() {}

    public ErrorEvent(String type, String message) {
        this.type = type;
        this.message = message;
    }

    public static ErrorEvent of(String message) {
        return new ErrorEvent("ERROR", message);
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
