package com.inkwell.bookshop.repository;

import com.inkwell.bookshop.model.CustomerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {}