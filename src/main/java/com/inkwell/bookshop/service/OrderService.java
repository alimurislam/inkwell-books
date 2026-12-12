package com.inkwell.bookshop.service;

import com.inkwell.bookshop.model.BookOrder;
import com.inkwell.bookshop.repository.BookOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Reading orders: a customer's own order history, and every order for admins. Orders are created by {@link CheckoutService}. */
@Service
@Transactional(readOnly = true)
public class OrderService {

    private final BookOrderRepository repository;

    public OrderService(BookOrderRepository repository) {
        this.repository = repository;
    }

    public List<BookOrder> ordersOf(Long customerId) {
        return repository.findByCustomerIdOrderByPlacedAtDescIdDesc(customerId);
    }

    public long countOf(Long customerId) {
        return repository.countByCustomerId(customerId);
    }

    /** One of this customer's orders; another customer's order is "not found", never shown. */
    public BookOrder orderOf(Long customerId, Long orderId) {
        return repository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new NotFoundException("Order not found."));
    }

    // ---- Admin ----

    public List<BookOrder> all() {
        return repository.findAllByOrderByPlacedAtDescIdDesc();
    }

    public List<BookOrder> recent(int count) {
        return all().stream().limit(count).toList();
    }

    public BookOrder get(Long orderId) {
        return repository.findWithItemsById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found."));
    }

    public long count() {
        return repository.count();
    }

    public BigDecimal revenue() {
        return repository.totalRevenue();
    }
}
