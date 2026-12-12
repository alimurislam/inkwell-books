package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.PublisherProfile;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PublisherProfileRepository extends JpaRepository<PublisherProfile, Long> {

    @Override
    @EntityGraph(attributePaths = "user")
    List<PublisherProfile> findAll(Sort sort);
}
