package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.Book;
import com.inkwell.bookshop.model.BookOrder;
import com.inkwell.bookshop.model.CartItem;
import com.inkwell.bookshop.model.CustomerProfile;
import com.inkwell.bookshop.model.MyBook;
import com.inkwell.bookshop.model.OrderItem;
import com.inkwell.bookshop.repository.BookOrderRepository;
import com.inkwell.bookshop.repository.BookRepository;
import com.inkwell.bookshop.repository.CartItemRepository;
import com.inkwell.bookshop.repository.CustomerProfileRepository;
import com.inkwell.bookshop.repository.MyBookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns a customer's cart (or one "Buy now" book) into an order. Runs as one transaction:
 * either every book is bought (stock reduced, order saved, library updated, cart emptied)
 * or nothing changes.
 */
@Service
public class CheckoutService {

    private final CartItemRepository cartItemRepository;
    private final BookRepository bookRepository;
    private final MyBookRepository myBookRepository;
    private final BookOrderRepository orderRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final Clock clock;

    public CheckoutService(CartItemRepository cartItemRepository,
                           BookRepository bookRepository,
                           MyBookRepository myBookRepository,
                           BookOrderRepository orderRepository,
                           CustomerProfileRepository customerProfileRepository,
                           Clock clock) {
        this.cartItemRepository = cartItemRepository;
        this.bookRepository = bookRepository;
        this.myBookRepository = myBookRepository;
        this.orderRepository = orderRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.clock = clock;
    }

    private record Line(Book book, int quantity) {
    }

    /** Buys everything in the cart. */
    @Transactional
    public BookOrder checkout(Long customerId) {
        List<CartItem> items = cartItemRepository.findByCustomerIdOrderByIdAsc(customerId);
        if (items.isEmpty()) {
            throw new BusinessException("Your cart is empty.");
        }
        List<Line> lines = items.stream().map(i -> new Line(i.getBook(), i.getQuantity())).toList();
        BookOrder order = placeOrder(items.get(0).getCustomer(), lines);
        cartItemRepository.deleteByCustomerId(customerId);
        return order;
    }

    /** Buys one copy of one book straight away, without touching the cart. */
    @Transactional
    public BookOrder buyNow(Long customerId, Long bookId) {
        CustomerProfile customer = customerProfileRepository.findById(customerId)
                .orElseThrow(() -> new BusinessException("Customer profile not found."));
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BusinessException("Book not found."));
        return placeOrder(customer, List.of(new Line(book, 1)));
    }

    private BookOrder placeOrder(CustomerProfile customer, List<Line> lines) {
        BookOrder order = new BookOrder();
        order.setCustomer(customer);
        order.setPlacedAt(LocalDateTime.now(clock));

        BigDecimal total = BigDecimal.ZERO;
        List<MyBook> purchases = new ArrayList<>();
        for (Line line : lines) {
            Book book = line.book();
            int quantity = line.quantity();
            if (quantity < 1) {
                throw new BusinessException("Invalid quantity for \"" + book.getTitle() + "\".");
            }
            if (!book.isReleased(clock)) {
                throw new BusinessException("\"" + book.getTitle() + "\" isn't out yet. It can be bought from "
                        + book.getPublishedDate() + ".");
            }
            // Atomic "take from stock if enough left"; throwing here rolls back the whole order
            if (bookRepository.decrementStock(book.getId(), quantity) == 0) {
                throw new BusinessException("Not enough copies of \"" + book.getTitle()
                        + "\" left in stock. Please update your cart.");
            }

            OrderItem item = new OrderItem();
            item.setBook(book);
            item.setTitle(book.getTitle());
            item.setQuantity(quantity);
            item.setUnitPrice(book.getPrice());
            order.addItem(item);
            total = total.add(item.getSubtotal());

            for (int i = 0; i < quantity; i++) {
                MyBook myBook = new MyBook();
                myBook.setBook(book);
                myBook.setCustomer(customer);
                myBook.setPricePaid(book.getPrice());
                purchases.add(myBook);
            }
        }
        order.setTotal(total);
        BookOrder saved = orderRepository.save(order);
        myBookRepository.saveAll(purchases);
        return saved;
    }
}
