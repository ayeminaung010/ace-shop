package com.example.demo.Controller.admin;

import java.io.IOException;
import java.util.function.BiFunction;
import java.util.function.Function;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.daos.BrandRepository;
import com.example.demo.daos.ProductRepository;
import com.example.demo.daos.SubCategoryRepository;
import com.example.demo.model.Product;
import com.example.demo.service.ImageStorage;
import com.example.demo.service.NotFoundException;

import jakarta.validation.Valid;

@Controller
public class ProductController {
	private final ProductRepository productRepository;
	private final BrandRepository brandRepository;
	private final SubCategoryRepository subCategoryRepository;
	private final ImageStorage imageStorage;

	public ProductController(ProductRepository productRepository, BrandRepository brandRepository,
			SubCategoryRepository subCategoryRepository, ImageStorage imageStorage) {
		this.productRepository = productRepository;
		this.brandRepository = brandRepository;
		this.subCategoryRepository = subCategoryRepository;
		this.imageStorage = imageStorage;
	}

	@InitBinder("product")
	void protectFields(WebDataBinder binder) {
		binder.setDisallowedFields("id", "thumbnailImage", "orderProductsList", "createdTime", "updatedTime");
	}

	@GetMapping("/product")
	public String products(@RequestParam(name = "search", required = false) String query,
			@RequestParam(defaultValue = "1") int page, Model model) {
		return list(query, page, model, "admin/product/index",
				p -> productRepository.findAll(p), (q, p) -> productRepository.searchProducts(q, p));
	}

	@GetMapping("/product/discount")
	public String discounted(@RequestParam(name = "search", required = false) String query,
			@RequestParam(defaultValue = "1") int page, Model model) {
		return list(query, page, model, "admin/product/discountProduct",
				p -> productRepository.findByDiscountGreaterThan(0.0, p),
				(q, p) -> productRepository.findByDiscountContainingIgnoreCase(q, p));
	}

	@GetMapping("/product/outofstock")
	public String outOfStock(@RequestParam(name = "search", required = false) String query,
			@RequestParam(defaultValue = "1") int page, Model model) {
		return list(query, page, model, "admin/product/Outofstock",
				p -> productRepository.findByStockLessThanEqual(0, p),
				(q, p) -> productRepository.findByOutofstockContainingIgnoreCase(q, p));
	}

	private String list(String query, int page, Model model, String view, Function<Pageable, Page<Product>> all,
			BiFunction<String, Pageable, Page<Product>> search) {
		PageRequest pageRequest = PageRequest.of(Math.max(page, 1) - 1, 10, Sort.by("createdTime").descending());
		Page<Product> products = query == null || query.isBlank() ? all.apply(pageRequest)
				: search.apply(query.trim(), pageRequest);
		model.addAttribute("products", products.getContent());
		model.addAttribute("currentPage", products.getNumber() + 1);
		model.addAttribute("totalPages", products.getTotalPages());
		model.addAttribute("search", query);
		return view;
	}

	@GetMapping("/product/add")
	public String addProduct(Model model) {
		model.addAttribute("product", new Product());
		return form(model, "admin/product/add");
	}

	@PostMapping("/product/save")
	public String saveProduct(@RequestParam(name = "thumbImages", required = false) MultipartFile image,
			@Valid @ModelAttribute("product") Product product, BindingResult errors, RedirectAttributes redirect,
			Model model) {
		if (!errors.hasErrors() && productRepository.existsByNameIgnoreCase(product.getName())) {
			errors.rejectValue("name", "duplicate", "A product with this name already exists");
		}
		if (errors.hasErrors()) {
			return form(model, "admin/product/add");
		}
		try {
			product.setThumbnailImage(imageStorage.store(image));
		} catch (IOException | IllegalArgumentException e) {
			model.addAttribute("error", e.getMessage());
			return form(model, "admin/product/add");
		}
		productRepository.save(product);
		redirect.addFlashAttribute("success", "Product added.");
		return "redirect:/product";
	}

	@GetMapping("/product/details/{id}")
	public String productDetail(@PathVariable int id, Model model) {
		model.addAttribute("product", find(id));
		return "admin/product/show";
	}

	@GetMapping("/product/edit/{id}")
	public String productEdit(@PathVariable int id, Model model) {
		model.addAttribute("product", find(id));
		return form(model, "admin/product/update");
	}

	@PostMapping("/product/update/{id}")
	public String productUpdate(@PathVariable int id,
			@RequestParam(name = "thumbImages", required = false) MultipartFile image,
			@Valid @ModelAttribute("product") Product product, BindingResult errors, RedirectAttributes redirect,
			Model model) {
		Product existing = find(id);
		product.setId(id);
		product.setThumbnailImage(existing.getThumbnailImage());
		if (errors.hasErrors()) {
			return form(model, "admin/product/update");
		}
		try {
			String url = imageStorage.store(image);
			if (url != null) {
				imageStorage.delete(existing.getThumbnailImage());
				existing.setThumbnailImage(url);
			}
		} catch (IOException | IllegalArgumentException e) {
			model.addAttribute("error", e.getMessage());
			return form(model, "admin/product/update");
		}
		existing.setName(product.getName());
		existing.setBrand(product.getBrand());
		existing.setDescription(product.getDescription());
		existing.setDiscount(product.getDiscount());
		existing.setPrice(product.getPrice());
		existing.setStock(product.getStock());
		existing.setSubCategory(product.getSubCategory());
		productRepository.save(existing);
		redirect.addFlashAttribute("success", "Product updated.");
		return "redirect:/product";
	}

	@PostMapping("/product/delete")
	public String deleteProduct(@RequestParam int id, RedirectAttributes redirect) {
		Product product = find(id);
		try {
			productRepository.delete(product);
			imageStorage.delete(product.getThumbnailImage());
			redirect.addFlashAttribute("success", "Product deleted.");
		} catch (DataIntegrityViolationException e) {
			redirect.addFlashAttribute("error",
					"\"" + product.getName() + "\" appears in past orders, so it can't be deleted. Set its stock to 0 instead.");
		}
		return "redirect:/product";
	}

	private Product find(int id) {
		return productRepository.findById(id).orElseThrow(NotFoundException::new);
	}

	private String form(Model model, String view) {
		model.addAttribute("brands", brandRepository.findAll());
		model.addAttribute("subCategories", subCategoryRepository.findAll());
		return view;
	}
}
