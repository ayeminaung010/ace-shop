package com.example.demo.Controller.admin;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.daos.OrderRepository;
import com.example.demo.daos.UserRepository;
import com.example.demo.model.User;
import com.example.demo.service.NotFoundException;
import com.example.demo.service.UserOwnDetail;

import jakarta.validation.Valid;



@Controller
public class ManageUserController {
	@Autowired
	private UserRepository userRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private OrderRepository orderRepository;

	@InitBinder("user")
	void protectFields(WebDataBinder binder) {
		binder.setDisallowedFields("id", "role");
	}
	
	@GetMapping("/manageuser")
	public String showUser(@RequestParam(name = "search", required = false) String query,
			@RequestParam(defaultValue = "1") int page,
	         @RequestParam(defaultValue = "10") int size,
	         @RequestParam(defaultValue = "createdTime") String sortBy,
			Model model) {
		
		Page<User> usersPage;
		PageRequest pageRequest = PageRequest.of(page - 1, size, Sort.by(sortBy).descending());
		
		if (query != null && !query.isEmpty()) {
			usersPage = userRepo.findByNameContainingIgnoreCase(query.trim(), pageRequest);
		} else {
			usersPage = userRepo.findAll(pageRequest);
		}
		List<User> users = usersPage.getContent();
		User user = new User();
		model.addAttribute("user", user);
		model.addAttribute("userList", users);
		model.addAttribute("currentPage", usersPage.getNumber() + 1);
	    model.addAttribute("totalPages", usersPage.getTotalPages());
	    
		return "admin/manageuser/index";			
	}
	
	@GetMapping("/manageuser/add")
	public String addUser(Model model) {
		User user = new User();
		model.addAttribute("user", user);
		return "admin/manageuser/add";
	}
	@PostMapping("/manageuser/add")
	public String SaveUser(@ModelAttribute("user") @Valid User user, BindingResult bindingResult, RedirectAttributes redirectAttributes) {
		if (bindingResult.hasErrors()) {
			return "admin/manageuser/add";
		}
		user.setEmail(user.getEmail().trim().toLowerCase());
		User existingName = userRepo.findByName(user.getName());
		User existingEmail = userRepo.findByEmail(user.getEmail());
		String userPassword = passwordEncoder.encode(user.getPassword());
		user.setPassword(userPassword);
		user.setRole("ADMIN");
		if (existingEmail != null) {
			bindingResult.rejectValue("email", "error.user", "Email already exists");
			return "admin/manageuser/add";
		}
		if (existingName != null) {
			bindingResult.rejectValue("name", "error.user", "Name already exists");
			return "admin/manageuser/add";
		}
		userRepo.save(user);
		redirectAttributes.addFlashAttribute("success", "User Add successful!!");
		return "redirect:/manageuser";
	}
	
	
	@GetMapping("/manageuser/update/{id}")
	public String updateUser(@PathVariable("id") Integer id, Model model) {
		
		model.addAttribute("user", userRepo.findById(id).orElseThrow(NotFoundException::new));
		return "admin/manageuser/update";
	}
	
	@PostMapping("/manageuser/updating/{id}")
	public String editUser(@PathVariable("id") Integer id, @RequestParam String name, @RequestParam String email,
			RedirectAttributes redirectAttributes) {
		User user = userRepo.findById(id).orElseThrow(NotFoundException::new);
		email = email.trim().toLowerCase();
		User sameEmail = userRepo.findByEmail(email);
		if (name.isBlank() || !email.contains("@")) {
			redirectAttributes.addFlashAttribute("error", "Please enter a name and a valid email.");
			return "redirect:/manageuser/update/" + id;
		}
		if (sameEmail != null && sameEmail.getId() != id) {
			redirectAttributes.addFlashAttribute("error", "That email is already used by another account.");
			return "redirect:/manageuser/update/" + id;
		}
		user.setName(name.trim());
		user.setEmail(email);
		userRepo.save(user);
		redirectAttributes.addFlashAttribute("success", "User updated.");
		return "redirect:/manageuser";
	}

	@PostMapping("/manageuser/delete")
	public String deleteUser(@RequestParam int id, @AuthenticationPrincipal UserOwnDetail me,
			RedirectAttributes redirectAttributes) {
		User user = userRepo.findById(id).orElseThrow(NotFoundException::new);
		if (user.getId() == me.getId()) {
			redirectAttributes.addFlashAttribute("error", "You can't delete your own account.");
		} else if (orderRepository.existsByUserId(id)) {
			// deleting would cascade away their order history and the shop's sales records
			redirectAttributes.addFlashAttribute("error", user.getName() + " has orders, so the account is kept for your records.");
		} else {
			userRepo.delete(user);
			redirectAttributes.addFlashAttribute("success", "User deleted.");
		}
		return "redirect:/manageuser";
	}
}
