package com.example.demo.service;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.demo.daos.UserRepository;
import com.example.demo.model.User;

@Service
public class AppUserDetailService implements UserDetailsService {
	private final UserRepository userRepository;

	public AppUserDetailService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		User user = userRepository.findByEmail(email == null ? null : email.trim().toLowerCase());
		if (user == null) {
			throw new UsernameNotFoundException("Unknown email");
		}
		return new UserOwnDetail(user);
	}
}
