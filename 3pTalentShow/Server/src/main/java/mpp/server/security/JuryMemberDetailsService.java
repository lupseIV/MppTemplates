package mpp.server.security;

import mpp.repository.JuryMemberRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class JuryMemberDetailsService extends AppUserDetailsService{

    private JuryMemberRepository juryMemberRepo;

    public JuryMemberDetailsService(JuryMemberRepository juryMemberRepo) {
        this.juryMemberRepo = juryMemberRepo;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return juryMemberRepo.findByUsername(username)
                .map(j -> new AppUserDetails(j.getUsername(), j.getPassword()));
    }
}
