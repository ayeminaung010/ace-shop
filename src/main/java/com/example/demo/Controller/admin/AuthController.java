package com.example.demo.Controller.admin;

import java.security.SecureRandom;
import java.time.Instant;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.thymeleaf.context.Context;

import com.example.demo.daos.UserRepository;
import com.example.demo.model.User;
import com.example.demo.service.MailService;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
public class AuthController {
	static final int MIN_PASSWORD = 6;
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String RESET = "passwordReset";

	private final UserRepository userRepository;
	private final MailService mailService;
	private final PasswordEncoder passwordEncoder;

	public AuthController(UserRepository userRepository, MailService mailService, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.mailService = mailService;
		this.passwordEncoder = passwordEncoder;
	}

	/** Pending password reset, kept server-side so the browser can't pick whose password changes. */
	record Reset(int userId, String email, String code, Instant expires, int attempts, boolean verified)
			implements java.io.Serializable {
		Reset attempt() {
			return new Reset(userId, email, code, expires, attempts + 1, verified);
		}

		Reset verify() {
			return new Reset(userId, email, code, expires, attempts, true);
		}

		boolean usable() {
			return Instant.now().isBefore(expires) && attempts < 5;
		}
	}

	@InitBinder("user")
	void protectFields(WebDataBinder binder) {
		binder.setDisallowedFields("id", "role"); // never let a form choose its own id or role
	}

	@GetMapping("/login")
	public String login() {
		return "login";
	}

	@GetMapping("/signup")
	public String signUp(Model model) {
		model.addAttribute("user", new User());
		return "signup";
	}

	@PostMapping("/signup")
	public String register(@Valid User user, BindingResult bindingResult, Model model,
			RedirectAttributes redirectAttributes) {
		if (bindingResult.hasErrors()) {
			return "signup";
		}
		user.setEmail(user.getEmail().trim().toLowerCase());
		if (user.getPassword().length() < MIN_PASSWORD) {
			model.addAttribute("error", "Password must be at least " + MIN_PASSWORD + " characters.");
		} else if (!user.getPassword().equals(user.getConfirmPassword())) {
			model.addAttribute("error", "Passwords do not match.");
		} else if (userRepository.findByEmail(user.getEmail()) != null) {
			model.addAttribute("error", "An account with this email already exists.");
		} else {
			user.setRole("USER");
			user.setPassword(passwordEncoder.encode(user.getPassword()));
			userRepository.save(user);
			redirectAttributes.addFlashAttribute("success", "Account created. You can sign in now.");
			return "redirect:/login";
		}
		return "signup";
	}

	@GetMapping("/auth/forgotPassword")
	public String forgotPassword() {
		return "auth/forgot-password";
	}

	@PostMapping("/auth/sendOTP")
	public String sendOtp(@RequestParam String email, HttpSession session, Model model) {
		User user = userRepository.findByEmail(email.trim().toLowerCase());
		if (user != null) {
			String code = String.valueOf(100000 + RANDOM.nextInt(900000));
			session.setAttribute(RESET,
					new Reset(user.getId(), user.getEmail(), code, Instant.now().plusSeconds(600), 0, false));
			Context context = new Context();
			context.setVariable("OTPcode", code);
			mailService.send(user.getEmail(), "Your ACE Shop verification code", "mail/otp-mail", context);
		} else {
			session.removeAttribute(RESET);
		}
		// same answer either way, so the form can't be used to discover registered emails
		model.addAttribute("email", email);
		model.addAttribute("success", "If that email has an account, a 6-digit code is on its way. It expires in 10 minutes.");
		return "auth/otp";
	}

	@PostMapping("/auth/otp/confirm")
	public String confirmOtp(@RequestParam String otpCode, HttpSession session, Model model) {
		Reset reset = (Reset) session.getAttribute(RESET);
		if (reset == null || !reset.usable()) {
			session.removeAttribute(RESET);
			model.addAttribute("error", "That code has expired. Please request a new one.");
			return "auth/forgot-password";
		}
		if (!reset.code().equals(otpCode.trim())) {
			session.setAttribute(RESET, reset.attempt());
			model.addAttribute("email", reset.email());
			model.addAttribute("error", "Invalid code. Please try again.");
			return "auth/otp";
		}
		session.setAttribute(RESET, reset.verify());
		return "auth/reset-password";
	}

	@PostMapping("/auth/new-password")
	public String resetPassword(@RequestParam String password, @RequestParam String confirmPassword,
			HttpSession session, Model model, RedirectAttributes redirectAttributes) {
		Reset reset = (Reset) session.getAttribute(RESET);
		if (reset == null || !reset.verified() || !reset.usable()) {
			session.removeAttribute(RESET);
			model.addAttribute("error", "Your reset session has expired. Please start again.");
			return "auth/forgot-password";
		}
		if (password.length() < MIN_PASSWORD) {
			model.addAttribute("error", "Password must be at least " + MIN_PASSWORD + " characters.");
			return "auth/reset-password";
		}
		if (!password.equals(confirmPassword)) {
			model.addAttribute("error", "Passwords do not match.");
			return "auth/reset-password";
		}
		User user = userRepository.findById(reset.userId()).orElseThrow();
		user.setPassword(passwordEncoder.encode(password));
		userRepository.save(user);
		session.removeAttribute(RESET);
		redirectAttributes.addFlashAttribute("success", "Password changed. You can sign in now.");
		return "redirect:/login";
	}
}
