package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.PasswordResetRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PasswordResetRequestRepository extends JpaRepository<PasswordResetRequest, Long> {

    List<PasswordResetRequest> findAllByOrderByRequestedAtAsc();

    Optional<PasswordResetRequest> findByUserId(Long userId);

    @Modifying
    @Query("DELETE FROM PasswordResetRequest r WHERE r.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
