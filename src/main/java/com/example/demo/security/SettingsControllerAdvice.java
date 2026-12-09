package com.example.demo.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.example.demo.daos.CategoryRepository;
import com.example.demo.model.Category;
import com.example.demo.service.CartService;

import jakarta.servlet.http.HttpServletRequest;

/** Data every page layout needs (navigation and cart badge). Page-specific data belongs in its controller. */
@ControllerAdvice
public class SettingsControllerAdvice {
	private final CategoryRepository categoryRepository;
	private final CartService cartService;

	public SettingsControllerAdvice(CategoryRepository categoryRepository, CartService cartService) {
		this.categoryRepository = categoryRepository;
		this.cartService = cartService;
	}

	@ModelAttribute("servletPath")
	String servletPath(HttpServletRequest request) {
		return request.getServletPath();
	}

	@ModelAttribute("categoryList")
	List<Category> categories() {
		return categoryRepository.findAll();
	}

	@ModelAttribute("deliveryFee")
	double deliveryFee(@Value("${app.delivery-fee}") double fee) {
		return fee;
	}

	@ModelAttribute("cartItemCount")
	int cartCount(HttpServletRequest request) {
		var session = request.getSession(false);
		return session == null ? 0 : cartService.count(session);
	}
}
