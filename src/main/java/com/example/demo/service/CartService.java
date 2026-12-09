package com.example.demo.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.demo.daos.ProductRepository;
import com.example.demo.model.Product;

import jakarta.servlet.http.HttpSession;

/**
 * Session cart holding only product ids and quantities. Prices, names and stock
 * always come from the database, so the client can't tamper with them.
 */
@Service
public class CartService {
	private static final String KEY = "cart";

	private final ProductRepository productRepository;
	private final double deliveryFee;

	public CartService(ProductRepository productRepository, @Value("${app.delivery-fee}") double deliveryFee) {
		this.productRepository = productRepository;
		this.deliveryFee = deliveryFee;
	}

	public record Line(Product product, int quantity) {
		public double total() {
			return product.getDiscountPrice() * quantity;
		}
	}

	public record Summary(List<Line> lines, double subtotal, double deliveryFee) {
		public double total() {
			return lines.isEmpty() ? 0 : subtotal + deliveryFee;
		}

		public boolean isEmpty() {
			return lines.isEmpty();
		}
	}

	@SuppressWarnings("unchecked")
	private Map<Integer, Integer> items(HttpSession session) {
		Object cart = session.getAttribute(KEY);
		if (cart instanceof Map<?, ?> map) {
			return (Map<Integer, Integer>) map;
		}
		Map<Integer, Integer> fresh = new LinkedHashMap<>();
		session.setAttribute(KEY, fresh);
		return fresh;
	}

	/** Adds to the existing quantity; returns the quantity actually in the cart (capped at stock). */
	public int add(HttpSession session, int productId, int quantity) {
		return set(session, productId, items(session).getOrDefault(productId, 0) + quantity);
	}

	/** Sets the quantity, removing the line when it drops to zero; returns the stored quantity. */
	public int set(HttpSession session, int productId, int quantity) {
		Map<Integer, Integer> items = items(session);
		int stock = productRepository.findById(productId).map(Product::getStock).orElse(0);
		int capped = Math.min(Math.max(quantity, 0), stock);
		if (capped == 0) {
			items.remove(productId);
		} else {
			items.put(productId, capped);
		}
		session.setAttribute(KEY, items); // re-set so session replication sees the change
		return capped;
	}

	public int count(HttpSession session) {
		Object cart = session.getAttribute(KEY);
		return cart instanceof Map<?, ?> map ? map.values().stream().mapToInt(q -> (Integer) q).sum() : 0;
	}

	public Summary summary(HttpSession session) {
		Map<Integer, Integer> items = items(session);
		Map<Integer, Product> products = new LinkedHashMap<>();
		productRepository.findAllById(items.keySet()).forEach(p -> products.put(p.getId(), p));

		List<Line> lines = new ArrayList<>();
		double subtotal = 0;
		for (Map.Entry<Integer, Integer> e : items.entrySet()) {
			Product product = products.get(e.getKey());
			int quantity = product == null ? 0 : Math.min(e.getValue(), product.getStock());
			if (quantity > 0) {
				Line line = new Line(product, quantity);
				lines.add(line);
				subtotal += line.total();
			}
		}
		return new Summary(lines, subtotal, deliveryFee);
	}

	public void clear(HttpSession session) {
		session.removeAttribute(KEY);
	}
}
