package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.User;
import com.inkwell.bookshop.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read access to users. Creating, changing and deleting accounts is in {@link AccountService}. */
@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<User> findAll() {
        return userRepository.findAll(Sort.by("username"));
    }

    public User get(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found."));
    }

    /**
     * Users whose username or name contains the query (any case) and, if role is given
     * ("admin", "author", "publisher" or "customer"), who have that role.
     */
    public List<User> search(String query, String role) {
        String q = query == null ? "" : query.strip().toLowerCase(java.util.Locale.ROOT);
        String wanted = role == null || role.isBlank() ? null : role.strip().toLowerCase(java.util.Locale.ROOT);
        return findAll().stream()
                .filter(u -> q.isEmpty()
                        || u.getUsername().toLowerCase(java.util.Locale.ROOT).contains(q)
                        || (u.getName() != null && u.getName().toLowerCase(java.util.Locale.ROOT).contains(q)))
                .filter(u -> wanted == null || wanted.equals(AccountService.currentRole(u)))
                .toList();
    }

    /** Number of users per role, for the admin dashboard. */
    public java.util.Map<String, Long> countByRole() {
        java.util.Map<String, Long> counts = new java.util.LinkedHashMap<>();
        for (String role : List.of("customer", "author", "publisher", "admin")) counts.put(role, 0L);
        findAll().forEach(u -> counts.merge(AccountService.currentRole(u), 1L, Long::sum));
        return counts;
    }

    public long count() {
        return userRepository.count();
    }
}
