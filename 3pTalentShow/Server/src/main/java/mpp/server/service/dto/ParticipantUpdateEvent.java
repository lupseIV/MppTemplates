package mpp.server.service.dto;

public class ParticipantUpdateEvent {

    private String type;
    private ParticipantDto participant;

    public ParticipantUpdateEvent() {}

    public ParticipantUpdateEvent(String type, ParticipantDto participant) {
        this.type = type;
        this.participant = participant;
    }

    public static ParticipantUpdateEvent of(ParticipantDto participant) {
        return new ParticipantUpdateEvent("PARTICIPANT_UPDATE", participant);
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public ParticipantDto getParticipant() { return participant; }
    public void setParticipant(ParticipantDto participant) { this.participant = participant; }
}
