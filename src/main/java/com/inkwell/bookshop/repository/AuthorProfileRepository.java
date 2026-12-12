package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.AuthorProfile;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuthorProfileRepository extends JpaRepository<AuthorProfile, Long> {

    @Override
    @EntityGraph(attributePaths = "user")
    List<AuthorProfile> findAll(Sort sort);
}
