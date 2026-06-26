package mpp.model;

import jakarta.persistence.*;

@Entity
@Table(name = "grades")
public class Grade implements Identifiable<Long>{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "jury_member_id")
    private JuryMember juryMember;

    @ManyToOne
    @JoinColumn(name = "participant_id")
    private Participant participant;

    private int grade;

    public Grade() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public JuryMember getJuryMember() {
        return juryMember;
    }

    public void setJuryMember(JuryMember juryMember) {
        this.juryMember = juryMember;
    }

    public Participant getParticipant() {
        return participant;
    }

    public void setParticipant(Participant participant) {
        this.participant = participant;
    }

    public int getGrade() {
        return grade;
    }

    public void setGrade(int grade) {
        this.grade = grade;
    }
}
