package mpp.server.security;

import mpp.repository.JuryMemberRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class JuryDetailsService extends AppUserDetailsService{

    private final JuryMemberRepository repo;

    public JuryDetailsService(JuryMemberRepository repo) {
        this.repo = repo;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return repo.findByUsername(username).map(u -> new AppUserDetails(u.getUsername(), u.getPassword()));
    }
}
