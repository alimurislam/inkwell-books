package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.PasswordResetRequest;
import com.inkwell.bookshop.repository.PasswordResetRequestRepository;
import com.inkwell.bookshop.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Forgotten passwords. Without email, a user asks for a reset and an admin sets a new
 * password from the user's edit page; saving a new password closes the request.
 */
@Service
@Transactional(readOnly = true)
public class PasswordResetService {

    private final PasswordResetRequestRepository repository;
    private final UserRepository userRepository;
    private final Clock clock;

    public PasswordResetService(PasswordResetRequestRepository repository, UserRepository userRepository, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Files a request for this username. Unknown usernames are ignored without saying so,
     * so the form can't be used to find out which accounts exist. Asking again only
     * refreshes the time and note.
     */
    @Transactional
    public void request(String username, String note) {
        if (username == null || username.isBlank()) return;
        String cleanNote = note == null || note.isBlank() ? null : note.strip();
        if (cleanNote != null && cleanNote.length() > 500) cleanNote = cleanNote.substring(0, 500);
        String finalNote = cleanNote;
        userRepository.findByUsername(username.strip()).ifPresent(user -> {
            PasswordResetRequest request = repository.findByUserId(user.getId()).orElseGet(() -> {
                PasswordResetRequest r = new PasswordResetRequest();
                r.setUser(user);
                return r;
            });
            request.setRequestedAt(LocalDateTime.now(clock));
            request.setNote(finalNote);
            repository.save(request);
        });
    }

    public List<PasswordResetRequest> open() {
        return repository.findAllByOrderByRequestedAtAsc();
    }

    /** The open request for this user, or null. */
    public PasswordResetRequest openFor(Long userId) {
        return repository.findByUserId(userId).orElse(null);
    }

    /** Called when an admin sets a new password, or dismisses the request. */
    @Transactional
    public void close(Long userId) {
        repository.deleteByUserId(userId);
    }
}
