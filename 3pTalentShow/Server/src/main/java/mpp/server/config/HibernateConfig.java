package mpp.server.config;

import jakarta.websocket.MessageHandler;
import mpp.model.Grade;
import mpp.model.JuryMember;
import mpp.model.Participant;
import mpp.repository.HibernateUtils;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

@Configuration
public class HibernateConfig {

    @PostConstruct
    public void initHibernate() {
        HibernateUtils.configure(
                // TODO: add your entity classes here, e.g.:
                JuryMember.class,
                Participant.class,
                Grade.class
        );
    }
}
