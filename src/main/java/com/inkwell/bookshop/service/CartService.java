package com.inkwell.bookshop.service;

import com.inkwell.bookshop.dto.RemovedCartItem;
import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.CartItem;
import com.inkwell.bookshop.model.CustomerProfile;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.CartItemRepository;
import com.inkwell.bookshop.repository.CustomerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** A customer's shopping cart. Every change checks that the item belongs to that customer. */
@Service
@Transactional(readOnly = true)
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final BookRepository bookRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final Clock clock;

    public CartService(CartItemRepository cartItemRepository,
                       BookRepository bookRepository,
                       CustomerProfileRepository customerProfileRepository,
                       Clock clock) {
        this.clock = clock;
        this.cartItemRepository = cartItemRepository;
        this.bookRepository = bookRepository;
        this.customerProfileRepository = customerProfileRepository;
    }

    public List<CartItem> items(Long customerId) {
        return cartItemRepository.findByCustomerIdOrderByIdAsc(customerId);
    }

    /** Number of copies in the cart, for the navigation badge. */
    public long count(Long customerId) {
        return cartItemRepository.sumQuantityByCustomerId(customerId);
    }

    public Set<Long> bookIds(Long customerId) {
        return items(customerId).stream().map(i -> i.getBook().getId()).collect(Collectors.toSet());
    }

    public boolean contains(Long customerId, Long bookId) {
        return cartItemRepository.existsByCustomerIdAndBookId(customerId, bookId);
    }

    public static BigDecimal subtotal(CartItem item) {
        return item.getSubtotal();
    }

    public static BigDecimal total(List<CartItem> items) {
        return items.stream().map(CartService::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public void add(Long customerId, Long bookId) {
        add(customerId, bookId, 1);
    }

    /** Adds {@code copies} copies (used by Undo after a removal). Fails if the stock can't cover them. */
    @Transactional
    public void add(Long customerId, Long bookId, int copies) {
        if (copies < 1) {
            throw new BusinessException("Quantity must be at least 1.");
        }
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BusinessException("Book not found."));
        if (!book.isReleased(clock)) {
            throw new BusinessException("\"" + book.getTitle() + "\" isn't out yet. It can be bought from "
                    + book.getPublishedDate() + ".");
        }
        Optional<CartItem> existingItem = cartItemRepository.findByCustomerIdAndBookId(customerId, bookId);
        int newQuantity = existingItem.map(CartItem::getQuantity).orElse(0) + copies;
        checkStock(book, newQuantity);

        CartItem cartItem = existingItem.orElseGet(() -> {
            CustomerProfile customer = customerProfileRepository.findById(customerId)
                    .orElseThrow(() -> new BusinessException("Customer profile not found."));
            CartItem item = new CartItem();
            item.setCustomer(customer);
            item.setBook(book);
            return item;
        });
        cartItem.setQuantity(newQuantity);
        cartItemRepository.save(cartItem);
    }

    /** Removes the item and returns what it held, so the caller can offer Undo. */
    @Transactional
    public RemovedCartItem remove(Long customerId, Long cartItemId) {
        CartItem item = findOwnItem(customerId, cartItemId);
        RemovedCartItem removed = new RemovedCartItem(item.getBook().getId(), item.getBook().getTitle(), item.getQuantity());
        cartItemRepository.delete(item);
        return removed;
    }

    @Transactional
    public void updateQuantity(Long customerId, Long itemId, int quantity) {
        if (quantity < 1) {
            throw new BusinessException("Quantity must be at least 1. Use Remove to take a book out of your cart.");
        }
        CartItem item = findOwnItem(customerId, itemId);
        checkStock(item.getBook(), quantity);
        item.setQuantity(quantity);
        cartItemRepository.save(item);
    }

    // Only returns the item if it belongs to this customer, so nobody can change another customer's cart
    private CartItem findOwnItem(Long customerId, Long itemId) {
        return cartItemRepository.findByIdAndCustomerId(itemId, customerId)
                .orElseThrow(() -> new BusinessException("Cart item not found."));
    }

    private static void checkStock(Book book, int wanted) {
        int inStock = book.getQuantity();
        if (inStock <= 0) {
            throw new BusinessException("\"" + book.getTitle() + "\" is out of stock.");
        }
        if (wanted > inStock) {
            throw new BusinessException("Only " + (inStock == 1 ? "1 copy" : inStock + " copies")
                    + " of \"" + book.getTitle() + "\" in stock.");
        }
    }
}
