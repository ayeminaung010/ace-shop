package com.example.demo.Controller.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.daos.OrderRepository;
import com.example.demo.model.Order;
import com.example.demo.service.AccountService;
import com.example.demo.service.CartService;
import com.example.demo.service.NotFoundException;
import com.example.demo.service.UserOwnDetail;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class UserController {
	private final OrderRepository orderRepository;
	private final AccountService accountService;
	private final CartService cartService;

	public UserController(OrderRepository orderRepository, AccountService accountService, CartService cartService) {
		this.orderRepository = orderRepository;
		this.accountService = accountService;
		this.cartService = cartService;
	}

	/** Landing page after login. */
	@GetMapping("/home")
	public String home(@AuthenticationPrincipal UserOwnDetail me, HttpSession session) {
		if ("ADMIN".equals(me.getUser().getRole())) {
			return "redirect:/admin/home";
		}
		return cartService.count(session) > 0 ? "redirect:/cart" : "redirect:/";
	}

	@GetMapping("/user/profile")
	public String profile(@AuthenticationPrincipal UserOwnDetail me, Model model) {
		model.addAttribute("user", me.getUser());
		return "user/account/profile";
	}

	@PostMapping("/user/profile/update")
	public String updateProfile(@AuthenticationPrincipal UserOwnDetail me, @RequestParam String name,
			@RequestParam String email, RedirectAttributes redirect) {
		String error = accountService.updateProfile(me, name, email);
		redirect.addFlashAttribute(error == null ? "success" : "error", error == null ? "Profile updated." : error);
		return "redirect:/user/profile";
	}

	@GetMapping("/user/changepassword")
	public String changePassword() {
		return "user/account/changePassword";
	}

	@PostMapping("/user/changepassword/edit")
	public String editPassword(@AuthenticationPrincipal UserOwnDetail me, @RequestParam String currentPassword,
			@RequestParam String password, @RequestParam String confirmPassword, RedirectAttributes redirect) {
		String error = accountService.changePassword(me, currentPassword, password, confirmPassword);
		redirect.addFlashAttribute(error == null ? "success" : "error", error == null ? "Password changed." : error);
		return "redirect:/user/changepassword";
	}

	@GetMapping({ "/user/orderhistory", "/user/paymenthistory" })
	public String orders(@AuthenticationPrincipal UserOwnDetail me, @RequestParam(defaultValue = "1") int page,
			Model model, HttpServletRequest request) {
		Page<Order> orders = orderRepository.findByUserId(me.getId(),
				PageRequest.of(Math.max(page, 1) - 1, 10, Sort.by("createdTime").descending()));
		model.addAttribute("orders", orders.getContent());
		model.addAttribute("currentPage", orders.getNumber() + 1);
		model.addAttribute("totalPages", orders.getTotalPages());
		return request.getServletPath().endsWith("paymenthistory") ? "user/account/paymentHistory"
				: "user/account/orderHistory";
	}

	@GetMapping("/orderhistory/detail/{id}")
	public String orderDetail(@PathVariable int id, @AuthenticationPrincipal UserOwnDetail me, Model model) {
		model.addAttribute("order", ownOrder(id, me));
		return "user/account/orderDetail";
	}

	@GetMapping("/user/order/slip/{id}")
	public String slip(@PathVariable int id, @AuthenticationPrincipal UserOwnDetail me, Model model) {
		model.addAttribute("order", ownOrder(id, me));
		return "user/order-slip/index";
	}

	/** Payment detail is looked up through the order, so it's owned by definition. */
	@GetMapping("/paymenthistory/detail/{orderId}")
	public String paymentDetail(@PathVariable int orderId, @AuthenticationPrincipal UserOwnDetail me, Model model) {
		model.addAttribute("order", ownOrder(orderId, me));
		return "user/account/paymentDetail";
	}

	private Order ownOrder(int id, UserOwnDetail me) {
		return orderRepository.findById(id).filter(o -> o.getUser().getId() == me.getId())
				.orElseThrow(NotFoundException::new);
	}
}
