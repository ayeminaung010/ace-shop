package com.example.demo.Controller.admin;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.daos.OrderRepository;
import com.example.demo.daos.ProductRepository;
import com.example.demo.daos.UserRepository;
import com.example.demo.service.AccountService;
import com.example.demo.service.OrderService;
import com.example.demo.service.UserOwnDetail;

@Controller
public class AdminController {
	private final OrderRepository orderRepository;
	private final ProductRepository productRepository;
	private final UserRepository userRepository;
	private final AccountService accountService;

	public AdminController(OrderRepository orderRepository, ProductRepository productRepository,
			UserRepository userRepository, AccountService accountService) {
		this.orderRepository = orderRepository;
		this.productRepository = productRepository;
		this.userRepository = userRepository;
		this.accountService = accountService;
	}

	@GetMapping("/admin/home")
	public String dashboard(Model model) {
		model.addAttribute("revenue", orderRepository.sumTotalByStatus(OrderService.SUCCESS));
		model.addAttribute("pendingRevenue", orderRepository.sumTotalByStatus(OrderService.PENDING));
		model.addAttribute("pendingCount", orderRepository.countByStatus(OrderService.PENDING));
		model.addAttribute("successCount", orderRepository.countByStatus(OrderService.SUCCESS));
		model.addAttribute("rejectedCount", orderRepository.countByStatus(OrderService.REJECTED));
		model.addAttribute("customerCount", userRepository.countByRole("USER"));
		model.addAttribute("productCount", productRepository.count());
		model.addAttribute("outOfStockCount", productRepository.countByStockLessThanEqual(0));
		model.addAttribute("recentOrders", orderRepository.findTop6ByOrderByCreatedTimeDesc());
		return "admin/home";
	}

	@GetMapping("/account/profile")
	public String profile(@AuthenticationPrincipal UserOwnDetail me, Model model) {
		model.addAttribute("user", me.getUser());
		return "admin/account/profile";
	}

	@PostMapping("/account/profile/update")
	public String updateProfile(@AuthenticationPrincipal UserOwnDetail me, @RequestParam String name,
			@RequestParam String email, RedirectAttributes redirect) {
		String error = accountService.updateProfile(me, name, email);
		redirect.addFlashAttribute(error == null ? "success" : "error", error == null ? "Profile updated." : error);
		return "redirect:/account/profile";
	}

	@GetMapping("/account/changePassword")
	public String changePassword() {
		return "admin/account/changePassword";
	}

	@PostMapping("/account/changePassword")
	public String editPassword(@AuthenticationPrincipal UserOwnDetail me, @RequestParam String currentPassword,
			@RequestParam String password, @RequestParam String confirmPassword, RedirectAttributes redirect) {
		String error = accountService.changePassword(me, currentPassword, password, confirmPassword);
		redirect.addFlashAttribute(error == null ? "success" : "error", error == null ? "Password changed." : error);
		return "redirect:/account/changePassword";
	}
}
