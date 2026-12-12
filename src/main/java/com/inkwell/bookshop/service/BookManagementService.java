package com.inkwell.bookshop.service;

import com.inkwell.bookshop.dto.BookForm;
import com.inkwell.bookshop.model.AuthorProfile;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.PublisherProfile;
import com.inkwell.bookshop.repository.AuthorProfileRepository;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.PublisherProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Book management shared by authors and publishers. Each book has one author and one
 * publisher; whichever of the two is logged in "owns" the book from their side and picks
 * the other party from a dropdown. Ownership is checked here, in one place.
 * Field rules (required title, price >= 0, ...) are on {@link BookForm}.
 */
@Service
@Transactional(readOnly = true)
public class BookManagementService {

    /** Which side of the book the logged-in user is on. */
    public enum Owner { AUTHOR, PUBLISHER }

    private final BookRepository bookRepository;
    private final AuthorProfileRepository authorRepo;
    private final PublisherProfileRepository publisherRepo;
    private final BookService bookService;

    public BookManagementService(BookRepository bookRepository,
                                 AuthorProfileRepository authorRepo,
                                 PublisherProfileRepository publisherRepo,
                                 BookService bookService) {
        this.bookRepository = bookRepository;
        this.authorRepo = authorRepo;
        this.publisherRepo = publisherRepo;
        this.bookService = bookService;
    }

    public List<Book> booksOf(Owner owner, Long ownerId) {
        return owner == Owner.AUTHOR
                ? bookRepository.findByAuthorIdOrderByTitleAsc(ownerId)
                : bookRepository.findByPublisherIdOrderByTitleAsc(ownerId);
    }


    /** The book, if it exists and belongs to this author/publisher. */
    public Book getOwnedBook(Owner owner, Long ownerId, Long bookId) {
        return bookRepository.findById(bookId)
                .filter(book -> isOwnedBy(book, owner, ownerId))
                .orElseThrow(() -> new NotFoundException("Book not found."));
    }

    /** Pre-filled edit form for one of the owner's books. */
    public BookForm formFor(Owner owner, Long ownerId, Long bookId) {
        Book book = getOwnedBook(owner, ownerId, bookId);
        Long otherPartyId = owner == Owner.AUTHOR ? book.getPublisher().getId() : book.getAuthor().getId();
        return BookForm.from(book, otherPartyId);
    }

    @Transactional
    public Book create(Owner owner, Long ownerId, BookForm form) {
        Book book = new Book();
        copyFields(form, book);
        if (book.getPublishedDate() == null) {
            book.setPublishedDate(LocalDate.now());
        }
        if (owner == Owner.AUTHOR) {
            book.setAuthor(authorRepo.findById(ownerId)
                    .orElseThrow(() -> new BusinessException("Author profile not found.")));
            book.setPublisher(findPublisher(form.getOtherPartyId()));
        } else {
            book.setPublisher(publisherRepo.findById(ownerId)
                    .orElseThrow(() -> new BusinessException("Publisher profile not found.")));
            book.setAuthor(findAuthor(form.getOtherPartyId()));
        }
        return bookRepository.save(book);
    }

    @Transactional
    public Book update(Owner owner, Long ownerId, Long bookId, BookForm form) {
        Book book = getOwnedBook(owner, ownerId, bookId);
        LocalDate keepDate = book.getPublishedDate();
        copyFields(form, book);
        if (book.getPublishedDate() == null) {
            book.setPublishedDate(keepDate);
        }
        if (owner == Owner.AUTHOR) {
            book.setPublisher(findPublisher(form.getOtherPartyId()));
        } else {
            book.setAuthor(findAuthor(form.getOtherPartyId()));
        }
        return bookRepository.save(book);
    }

    @Transactional
    public void delete(Owner owner, Long ownerId, Long bookId) {
        Book book = getOwnedBook(owner, ownerId, bookId);
        // Also refuses books that customers have already bought
        bookService.delete(book.getId());
    }

    /** Books customers bought; they can't be deleted. */
    public java.util.Set<Long> lockedBookIds() {
        return bookService.lockedBookIds();
    }

    private static boolean isOwnedBy(Book book, Owner owner, Long ownerId) {
        Long bookOwnerId = owner == Owner.AUTHOR
                ? (book.getAuthor() == null ? null : book.getAuthor().getId())
                : (book.getPublisher() == null ? null : book.getPublisher().getId());
        return ownerId != null && Objects.equals(bookOwnerId, ownerId);
    }

    private AuthorProfile findAuthor(Long id) {
        return authorRepo.findById(id).orElseThrow(() -> new BusinessException("Please choose a valid author."));
    }

    private PublisherProfile findPublisher(Long id) {
        return publisherRepo.findById(id).orElseThrow(() -> new BusinessException("Please choose a valid publisher."));
    }

    private static void copyFields(BookForm from, Book to) {
        to.setTitle(from.getTitle());
        to.setDescription(from.getDescription());
        to.setPrice(from.getPrice());
        to.setQuantity(from.getQuantity());
        to.setPublishedDate(from.getPublishedDate());
        to.setPages(from.getPages());
    }
}
