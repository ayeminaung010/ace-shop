package com.example.demo.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.demo.daos.UserRepository;
import com.example.demo.model.User;

/** Profile and password changes for the signed-in user (customers and admins share this). */
@Service
public class AccountService {
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public AccountService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	/** Returns an error message, or null on success. */
	public String updateProfile(UserOwnDetail me, String name, String email) {
		if (name == null || name.isBlank() || email == null || !email.contains("@")) {
			return "Please enter your name and a valid email.";
		}
		email = email.trim().toLowerCase();
		User sameEmail = userRepository.findByEmail(email);
		if (sameEmail != null && sameEmail.getId() != me.getId()) {
			return "That email is already used by another account.";
		}
		User user = userRepository.findById(me.getId()).orElseThrow();
		user.setName(name.trim());
		user.setEmail(email);
		userRepository.save(user);
		me.setUser(user); // keep the name in the header in sync
		return null;
	}

	/** Returns an error message, or null on success. */
	public String changePassword(UserOwnDetail me, String current, String password, String confirm) {
		User user = userRepository.findById(me.getId()).orElseThrow();
		if (current == null || !passwordEncoder.matches(current, user.getPassword())) {
			return "Your current password is incorrect.";
		}
		if (password == null || password.length() < 6) {
			return "New password must be at least 6 characters.";
		}
		if (!password.equals(confirm)) {
			return "New passwords do not match.";
		}
		user.setPassword(passwordEncoder.encode(password));
		userRepository.save(user);
		me.setUser(user);
		return null;
	}
}
