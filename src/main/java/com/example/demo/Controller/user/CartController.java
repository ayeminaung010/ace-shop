package com.example.demo.Controller.user;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.daos.PaymentTypeRepository;
import com.example.demo.model.Address;
import com.example.demo.model.Order;
import com.example.demo.model.Payment;
import com.example.demo.model.PaymentType;
import com.example.demo.service.CartService;
import com.example.demo.service.ImageStorage;
import com.example.demo.service.OrderService;
import com.example.demo.service.UserOwnDetail;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
public class CartController {
	static final String PAYPAL = "PayPal";

	private final CartService cartService;
	private final OrderService orderService;
	private final ImageStorage imageStorage;
	private final PaymentTypeRepository paymentTypeRepository;
	private final String paypalClientId;

	public CartController(CartService cartService, OrderService orderService, ImageStorage imageStorage,
			PaymentTypeRepository paymentTypeRepository, @Value("${paypal.client-id}") String paypalClientId) {
		this.cartService = cartService;
		this.orderService = orderService;
		this.imageStorage = imageStorage;
		this.paymentTypeRepository = paymentTypeRepository;
		this.paypalClientId = paypalClientId;
	}

	@InitBinder("address")
	void protectFields(WebDataBinder binder) {
		binder.setDisallowedFields("id", "order");
	}

	@GetMapping("/cart")
	public String cart(HttpSession session, Model model) {
		model.addAttribute("cart", cartService.summary(session));
		return "user/cart/index";
	}

	@PostMapping("/cart/add")
	public String add(@RequestParam int productId, @RequestParam(defaultValue = "1") int quantity,
			@RequestHeader(value = "Referer", required = false) String referer, HttpSession session,
			RedirectAttributes redirect) {
		int before = cartService.count(session);
		cartService.add(session, productId, Math.max(quantity, 1));
		redirect.addFlashAttribute(cartService.count(session) > before ? "success" : "error",
				cartService.count(session) > before ? "Added to your cart." : "No more stock available for this item.");
		return "redirect:" + backTo(referer);
	}

	@PostMapping("/cart/update")
	public String update(@RequestParam int productId, @RequestParam int quantity, HttpSession session) {
		cartService.set(session, productId, quantity);
		return "redirect:/cart";
	}

	@GetMapping("/cart/checkout")
	public String checkout(HttpSession session, Model model) {
		CartService.Summary cart = cartService.summary(session);
		if (cart.isEmpty()) {
			return "redirect:/cart";
		}
		if (!model.containsAttribute("address")) {
			model.addAttribute("address", new Address());
		}
		return checkoutPage(cart, model);
	}

	@PostMapping("/cart/checkout")
	public String placeOrder(@Valid @ModelAttribute("address") Address address, BindingResult addressErrors,
			@RequestParam(defaultValue = "") String paymentType, @RequestParam(defaultValue = "") String transactionId,
			@RequestParam(required = false) MultipartFile screenshot, @AuthenticationPrincipal UserOwnDetail me,
			HttpSession session, Model model, RedirectAttributes redirect) {
		CartService.Summary cart = cartService.summary(session);
		if (cart.isEmpty()) {
			return "redirect:/cart";
		}
		boolean paypal = PAYPAL.equals(paymentType) && !paypalClientId.isBlank();
		String error = checkoutError(addressErrors.hasErrors(), paypal, paymentType, transactionId, screenshot);
		if (error != null) {
			model.addAttribute("error", error);
			return checkoutPage(cart, model);
		}
		try {
			Payment payment = new Payment();
			payment.setPaymentType(paypal ? PAYPAL : paymentType);
			payment.setTransactionId(transactionId.trim());
			payment.setScreenshot(paypal ? null : imageStorage.store(screenshot));
			Order order = orderService.place(me.getUser(), cart, payment, address);
			cartService.clear(session);
			redirect.addFlashAttribute("placedOrder", order);
			return "redirect:/cart/success";
		} catch (OrderService.OutOfStockException | IllegalArgumentException e) {
			model.addAttribute("error", e.getMessage());
		} catch (IOException e) {
			model.addAttribute("error", "We couldn't save your screenshot. Please try again.");
		}
		return checkoutPage(cartService.summary(session), model);
	}

	private String checkoutError(boolean addressInvalid, boolean paypal, String paymentType, String transactionId,
			MultipartFile screenshot) {
		if (addressInvalid) {
			return "Please complete your delivery address.";
		}
		if (!paypal && paymentTypeRepository.findByPaymentTypeName(paymentType) == null) {
			return "Please choose a payment method.";
		}
		if (transactionId.isBlank()) {
			return "Please enter the transaction ID of your payment.";
		}
		if (!paypal && (screenshot == null || screenshot.isEmpty())) {
			return "Please upload a screenshot of your payment.";
		}
		return null;
	}

	@GetMapping("/cart/success")
	public String success(Model model) {
		return model.containsAttribute("placedOrder") ? "user/cart/successOrder" : "redirect:/user/orderhistory";
	}

	private String checkoutPage(CartService.Summary cart, Model model) {
		List<String> methods = paymentTypeRepository.findAll().stream().map(PaymentType::getPaymentTypeName).toList();
		model.addAttribute("cart", cart);
		model.addAttribute("paymentMethods", methods);
		model.addAttribute("paypalClientId", paypalClientId);
		return "user/cart/checkout";
	}

	/** Only redirect back to our own pages (a Referer is attacker-controllable). */
	static String backTo(String referer) {
		if (referer != null) {
			int start = referer.indexOf("://");
			int path = start < 0 ? -1 : referer.indexOf('/', start + 3);
			String target = path > 0 ? referer.substring(path) : "";
			if (target.startsWith("/") && !target.startsWith("//") && !target.startsWith("/\\")) {
				return target;
			}
		}
		return "/shop";
	}
}
