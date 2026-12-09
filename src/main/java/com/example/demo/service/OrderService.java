package com.example.demo.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.context.Context;

import com.example.demo.daos.OrderRepository;
import com.example.demo.daos.ProductRepository;
import com.example.demo.model.Address;
import com.example.demo.model.Order;
import com.example.demo.model.OrderProducts;
import com.example.demo.model.Payment;
import com.example.demo.model.User;

/**
 * Order lifecycle. Stock is reserved when the order is placed and given back if
 * the admin rejects it, so two customers can never buy the same last item.
 */
@Service
public class OrderService {
	public static final String PENDING = "PENDING", SUCCESS = "SUCCESS", REJECTED = "REJECTED";
	private static final SecureRandom RANDOM = new SecureRandom();

	private final OrderRepository orderRepository;
	private final ProductRepository productRepository;
	private final MailService mailService;

	public OrderService(OrderRepository orderRepository, ProductRepository productRepository, MailService mailService) {
		this.orderRepository = orderRepository;
		this.productRepository = productRepository;
		this.mailService = mailService;
	}

	public static class OutOfStockException extends RuntimeException {
		public OutOfStockException(String productName) {
			super("Sorry, \"" + productName + "\" no longer has enough stock. Please update your cart.");
		}
	}

	@Transactional
	public Order place(User user, CartService.Summary cart, Payment payment, Address address) {
		if (cart.isEmpty()) {
			throw new IllegalStateException("Your cart is empty.");
		}
		Order order = new Order();
		order.setOrderNumber(generateOrderNumber());
		order.setStatus(PENDING);
		order.setUser(user);
		order.setTotalPrice(cart.total());
		order.setAddress(address);
		payment.setStatus(PENDING);
		order.setPayment(payment);

		Set<OrderProducts> lines = new LinkedHashSet<>();
		for (CartService.Line line : cart.lines()) {
			// throwing rolls back every reservation made so far in this transaction
			if (productRepository.reserveStock(line.product().getId(), line.quantity()) == 0) {
				throw new OutOfStockException(line.product().getName());
			}
			OrderProducts item = new OrderProducts();
			item.setProduct(line.product());
			item.setQuantity(line.quantity());
			item.setTotalPrice(line.total());
			item.setOrderNumber(order.getOrderNumber());
			item.setOrder(order);
			lines.add(item);
		}
		order.setOrderProducts(lines);
		orderRepository.save(order);

		mailService.sendOrderMail(user.getEmail(), "We received your order " + order.getOrderNumber(),
				"mail/order/recieved", order);
		return order;
	}

	@Transactional
	public void accept(int orderId) {
		Order order = pending(orderId);
		order.setStatus(SUCCESS);
		order.getPayment().setStatus(SUCCESS);
		mailService.sendOrderMail(order.getUser().getEmail(), "Your order is confirmed!", "mail/order/confirm", order);
	}

	@Transactional
	public void reject(int orderId) {
		Order order = pending(orderId);
		order.setStatus(REJECTED);
		order.getPayment().setStatus(REJECTED);
		order.getOrderProducts().forEach(i -> productRepository.releaseStock(i.getProduct().getId(), i.getQuantity()));
		mailService.sendOrderMail(order.getUser().getEmail(), "Your order was rejected", "mail/order/reject", order);
	}

	private Order pending(int orderId) {
		Order order = orderRepository.findById(orderId).orElseThrow(NotFoundException::new);
		if (!PENDING.equals(order.getStatus())) {
			throw new IllegalStateException("Order " + order.getOrderNumber() + " was already processed.");
		}
		return order;
	}

	static String generateOrderNumber() {
		return "ACE-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"))
				+ String.format("%04d", RANDOM.nextInt(10_000));
	}
}
