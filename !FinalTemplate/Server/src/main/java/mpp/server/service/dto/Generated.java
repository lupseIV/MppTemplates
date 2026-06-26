package mpp.server.service.dto;

// 1 broadcast pentru fiecare alegere a unui jucator care trebuie sa ajunga si la restul, poate sa
// includa String nextTurn ca sa stie cine urmeaza
public record Generated(
        String generatedBy, // cine a generat valoare plus field cu ce a generat se mai adauga dupa
        String generatedValue,     // The word/coordinate/number they submitted
        String nextTurnUsername,   // Who must act next (null if waiting for round evaluation)
        Integer roundNumber
) {
}
