package com.example.demo.Controller.user;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

import com.example.demo.daos.CategoryRepository;
import com.example.demo.daos.ContactRepository;
import com.example.demo.daos.ProductRepository;
import com.example.demo.daos.SubCategoryRepository;
import com.example.demo.model.Contact;
import com.example.demo.model.Product;
import com.example.demo.service.NotFoundException;

import jakarta.validation.Valid;

@Controller
public class PageController {
	private static final Map<String, Sort> SORTS = Map.of(
			"newest", Sort.by("createdTime").descending(),
			"price-asc", Sort.by("price").ascending(),
			"price-desc", Sort.by("price").descending(),
			"name", Sort.by("name").ascending());

	private final ProductRepository productRepository;
	private final SubCategoryRepository subCategoryRepository;
	private final ContactRepository contactRepository;
	private final CategoryRepository categoryRepository;

	public PageController(ProductRepository productRepository, SubCategoryRepository subCategoryRepository,
			ContactRepository contactRepository, CategoryRepository categoryRepository) {
		this.categoryRepository = categoryRepository;
		this.productRepository = productRepository;
		this.subCategoryRepository = subCategoryRepository;
		this.contactRepository = contactRepository;
	}

	@InitBinder("contact")
	void protectFields(WebDataBinder binder) {
		binder.setDisallowedFields("id", "createdTime", "updatedTime");
	}

	@GetMapping("/")
	public String home(Model model) {
		model.addAttribute("newArrivals", productRepository.findTop8ByOrderByCreatedTimeDesc());
		List<Product> deals = productRepository.findTop8ByDiscountGreaterThanOrderByDiscountDesc(0.0);
		model.addAttribute("deals", deals);
		// the hero features the biggest-ticket deal; it reads better than a cheap one
		model.addAttribute("heroDeal", deals.stream().filter(p -> p.getStock() > 0)
				.max(Comparator.comparingDouble(Product::getPrice)).orElse(null));
		return "user/home";
	}

	@GetMapping("/shop")
	public String shop(@RequestParam(required = false) String q, @RequestParam(required = false) Integer cat,
			@RequestParam(required = false) Integer sub,
			@RequestParam(defaultValue = "newest") String sort, @RequestParam(defaultValue = "1") int page,
			Model model) {
		String query = q == null || q.isBlank() ? null : q.trim();
		Sort order = SORTS.getOrDefault(sort, SORTS.get("newest"));
		Page<Product> products = productRepository.browse(cat, sub, query, PageRequest.of(Math.max(page, 1) - 1, 12, order));
		model.addAttribute("products", products.getContent());
		model.addAttribute("totalItems", products.getTotalElements());
		model.addAttribute("currentPage", products.getNumber() + 1);
		model.addAttribute("totalPages", products.getTotalPages());
		model.addAttribute("q", query);
		model.addAttribute("cat", cat);
		model.addAttribute("sub", sub);
		model.addAttribute("sort", SORTS.containsKey(sort) ? sort : "newest");
		model.addAttribute("activeSub", sub == null ? null : subCategoryRepository.findById(sub).orElse(null));
		model.addAttribute("activeCat", cat == null ? null : categoryRepository.findById(cat).orElse(null));
		return "user/shop/index";
	}

	@GetMapping("/shop/detail/{id}")
	public String detail(@PathVariable int id, Model model) {
		Product product = productRepository.findById(id).orElseThrow(NotFoundException::new);
		model.addAttribute("product", product);
		model.addAttribute("relatedProducts", product.getSubCategory().getProducts().stream()
				.filter(p -> p.getId() != id).limit(4).toList());
		return "user/shop/detail";
	}

	@GetMapping("/contact")
	public String contact(Model model) {
		if (!model.containsAttribute("contact")) {
			model.addAttribute("contact", new Contact());
		}
		return "user/contact/index";
	}

	@PostMapping("/contact/message")
	public String sendMessage(@Valid @ModelAttribute("contact") Contact contact, BindingResult errors,
			RedirectAttributes redirect) {
		if (errors.hasErrors()) {
			return "user/contact/index";
		}
		contactRepository.save(contact);
		redirect.addFlashAttribute("success", "Thanks! Your message has been sent. We'll reply by email.");
		return "redirect:/contact";
	}
}
