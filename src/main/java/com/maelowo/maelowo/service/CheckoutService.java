package com.maelowo.maelowo.service;

import com.maelowo.maelowo.dto.CheckoutForm;
import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentMethod;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.entity.StockChangeType;
import com.maelowo.maelowo.repository.CustomerAccountRepository;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import com.maelowo.maelowo.repository.PaymentRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class CheckoutService {

    private final CustomerRepository customerRepository;
    private final CustomerAccountRepository accountRepository;
    private final CustomerOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;

    public CheckoutService(
            CustomerRepository customerRepository,
            CustomerAccountRepository accountRepository,
            CustomerOrderRepository orderRepository,
            PaymentRepository paymentRepository,
            ProductRepository productRepository,
            InventoryService inventoryService) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
    }

    @Transactional
    public CustomerOrder placeOrder(CheckoutForm form, Map<Long, Integer> cartItems, String accountEmail) {
        if (cartItems == null || cartItems.isEmpty()) {
            throw new EmptyCartException();
        }
        if (!StringUtils.hasText(form.getFullName()) || !StringUtils.hasText(form.getPhone())) {
            throw new InvalidCheckoutException("Enter your name and phone number.");
        }

        List<ProductOrderLine> orderLines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : cartItems.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue() < 1) {
                throw new InvalidCheckoutException("The cart contains an invalid item quantity.");
            }
            Product product = productRepository.findByIdAndActiveTrue(entry.getKey())
                    .orElseThrow(() -> new ProductUnavailableException());
            if (entry.getValue() > product.getStockQuantity()) {
                throw new StockConflictException(product.getName(), product.getStockQuantity());
            }
            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            total = total.add(lineTotal);
            orderLines.add(new ProductOrderLine(product, entry.getValue()));
        }
        if (total.precision() > 12) {
            throw new InvalidCheckoutException("The order total exceeds the supported amount. Contact MaeLowo Foods.");
        }

        CustomerAccount account = StringUtils.hasText(accountEmail)
                ? accountRepository.findByEmailIgnoreCase(accountEmail.trim())
                        .orElseThrow(AccountUnavailableException::new)
                : null;
        Customer customer;
        if (account == null) {
            customer = new Customer();
            customer.setFullName(form.getFullName().trim());
            customer.setPhone(form.getPhone().trim());
            customer.setEmail(StringUtils.hasText(form.getEmail()) ? form.getEmail().trim() : null);
            customer = customerRepository.saveAndFlush(customer);
        } else {
            customer = account.getCustomer();
            if (customer == null) {
                throw new AccountUnavailableException();
            }
        }

        CustomerOrder order = new CustomerOrder();
        order.setReference(newOrderReference());
        order.setCustomer(customer);
        order.setCustomerAccount(account);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(total);

        for (ProductOrderLine line : orderLines) {
            OrderItem item = new OrderItem();
            item.setProductId(line.product().getId());
            item.setProductName(line.product().getName());
            item.setProductSku(line.product().getSku());
            item.setQuantity(line.quantity());
            item.setUnitPrice(line.product().getPrice());
            order.addItem(item);
        }
        order = orderRepository.saveAndFlush(order);

        for (ProductOrderLine line : orderLines) {
            try {
                inventoryService.adjustStock(
                        line.product().getId(),
                        StockChangeType.STOCK_OUT,
                        line.quantity(),
                        "Customer order " + order.getReference() + " placed.",
                        account == null ? "Guest checkout" : "Customer account checkout");
            } catch (InventoryService.InsufficientStockException ex) {
                throw new StockConflictException(line.product().getName(), line.product().getStockQuantity(), ex);
            } catch (InventoryService.ProductNotFoundException ex) {
                throw new ProductUnavailableException();
            }
        }

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setMethod(PaymentMethod.MANUAL);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setAmount(total);
        paymentRepository.saveAndFlush(payment);
        return order;
    }

    @Transactional(readOnly = true)
    public Optional<CustomerOrder> findByReference(String reference) {
        return orderRepository.findByReferenceIgnoreCase(reference);
    }

    private String newOrderReference() {
        return "MLW-" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    private record ProductOrderLine(Product product, int quantity) {
    }

    public static class EmptyCartException extends RuntimeException {
        public EmptyCartException() {
            super("Your cart is empty.");
        }
    }

    public static class InvalidCheckoutException extends RuntimeException {
        public InvalidCheckoutException(String message) {
            super(message);
        }
    }

    public static class ProductUnavailableException extends RuntimeException {
        public ProductUnavailableException() {
            super("A product in your cart is no longer available. Review your cart and try again.");
        }
    }

    public static class StockConflictException extends RuntimeException {
        public StockConflictException(String productName, int availableStock) {
            super(productName + " has only " + availableStock + " unit(s) available. Review your cart.");
        }

        public StockConflictException(String productName, int availableStock, Throwable cause) {
            super(productName + " has only " + availableStock + " unit(s) available. Review your cart.", cause);
        }
    }

    public static class AccountUnavailableException extends RuntimeException {
        public AccountUnavailableException() {
            super("Your customer account could not be verified. Please sign in again before placing your order.");
        }
    }
}
