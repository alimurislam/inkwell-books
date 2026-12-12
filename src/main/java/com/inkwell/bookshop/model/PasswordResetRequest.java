package com.inkwell.bookshop.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * "I forgot my password." The store sends no email, so a request waits on the admin
 * dashboard until an admin sets a new password for the user (which closes it).
 */
@Entity
@Table(name = "password_reset_request")
public class PasswordResetRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(nullable = false)
    private LocalDateTime requestedAt;

    // Optional message from the user, e.g. how to reach them
    @Column(length = 500)
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
