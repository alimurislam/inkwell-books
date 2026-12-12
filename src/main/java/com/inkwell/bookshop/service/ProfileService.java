package com.inkwell.bookshop.service;

import com.inkwell.bookshop.dto.PartyOption;
import com.inkwell.bookshop.repository.AuthorProfileRepository;
import com.inkwell.bookshop.repository.PublisherProfileRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import com.inkwell.bookshop.model.AuthorProfile;
import com.inkwell.bookshop.model.PublisherProfile;

/** Author and publisher choices for the book forms. */
@Service
@Transactional(readOnly = true)
public class ProfileService {

    private final AuthorProfileRepository authorRepo;
    private final PublisherProfileRepository publisherRepo;

    public ProfileService(AuthorProfileRepository authorRepo, PublisherProfileRepository publisherRepo) {
        this.authorRepo = authorRepo;
        this.publisherRepo = publisherRepo;
    }

    public AuthorProfile author(Long id) {
        return authorRepo.findById(id).orElseThrow(() -> new NotFoundException("Author not found."));
    }

    public PublisherProfile publisher(Long id) {
        return publisherRepo.findById(id).orElseThrow(() -> new NotFoundException("Publisher not found."));
    }

    public List<PartyOption> authorOptions() {
        return authorRepo.findAll(Sort.unsorted()).stream()
                .map(a -> new PartyOption(a.getId(), a.getUser().getName()))
                .sorted(Comparator.comparing(PartyOption::label, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<PartyOption> publisherOptions() {
        return publisherRepo.findAll(Sort.unsorted()).stream()
                .map(p -> new PartyOption(p.getId(), p.getCompanyName() == null || p.getCompanyName().isBlank()
                        ? p.getUser().getName() : p.getCompanyName()))
                .sorted(Comparator.comparing(PartyOption::label, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
