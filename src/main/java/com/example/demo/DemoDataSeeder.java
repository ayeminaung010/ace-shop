package com.example.demo;

import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.daos.BrandRepository;
import com.example.demo.daos.CategoryRepository;
import com.example.demo.daos.ContactRepository;
import com.example.demo.daos.OrderRepository;
import com.example.demo.daos.PaymentTypeRepository;
import com.example.demo.daos.ProductRepository;
import com.example.demo.daos.SubCategoryRepository;
import com.example.demo.daos.UserRepository;
import com.example.demo.model.Address;
import com.example.demo.model.Brand;
import com.example.demo.model.Category;
import com.example.demo.model.Contact;
import com.example.demo.model.Order;
import com.example.demo.model.OrderProducts;
import com.example.demo.model.Payment;
import com.example.demo.model.PaymentType;
import com.example.demo.model.Product;
import com.example.demo.model.SubCategory;
import com.example.demo.model.User;
import com.example.demo.service.OrderService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Makes a fresh database usable: always ensures an admin exists, and on an empty
 * catalog loads the demo shop (products from seed/products.json, a customer, sample orders).
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {
	private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

	record SeedProduct(String name, String description, String category, String subCategory, String brand,
			double price, double discount, int stock, String image) {
	}

	private final UserRepository users;
	private final CategoryRepository categories;
	private final SubCategoryRepository subCategories;
	private final BrandRepository brands;
	private final ProductRepository products;
	private final PaymentTypeRepository paymentTypes;
	private final OrderRepository orders;
	private final ContactRepository contacts;
	private final PasswordEncoder encoder;
	private final ObjectMapper json;

	@Value("${app.seed-demo-data}")
	private boolean seedDemo;
	@Value("${ADMIN_EMAIL:admin@aceshop.dev}")
	private String adminEmail;
	@Value("${ADMIN_PASSWORD:admin123}")
	private String adminPassword;
	@Value("${app.delivery-fee}")
	private double deliveryFee;

	public DemoDataSeeder(UserRepository users, CategoryRepository categories, SubCategoryRepository subCategories,
			BrandRepository brands, ProductRepository products, PaymentTypeRepository paymentTypes,
			OrderRepository orders, ContactRepository contacts, PasswordEncoder encoder, ObjectMapper json) {
		this.users = users;
		this.categories = categories;
		this.subCategories = subCategories;
		this.brands = brands;
		this.products = products;
		this.paymentTypes = paymentTypes;
		this.orders = orders;
		this.contacts = contacts;
		this.encoder = encoder;
		this.json = json;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) throws Exception {
		if (users.countByRole("ADMIN") == 0) {
			user("Shop Admin", adminEmail, adminPassword, "ADMIN");
			log.info("Created admin account {}", adminEmail);
		}
		if (!seedDemo || categories.count() > 0) {
			return;
		}
		List<SeedProduct> seed;
		try (InputStream in = new ClassPathResource("seed/products.json").getInputStream()) {
			seed = json.readValue(in, new TypeReference<>() {
			});
		}
		Map<String, Category> cats = new HashMap<>();
		Map<String, SubCategory> subs = new HashMap<>();
		Map<String, Brand> brandMap = new HashMap<>();
		Map<String, Product> byName = new HashMap<>();
		for (SeedProduct s : seed) {
			Category cat = cats.computeIfAbsent(s.category(), n -> {
				Category c = new Category();
				c.setCategoryName(n);
				return categories.save(c);
			});
			SubCategory sub = subs.computeIfAbsent(s.subCategory(), n -> {
				SubCategory sc = new SubCategory();
				sc.setSubCategoryName(n);
				sc.setCategory(cat);
				return subCategories.save(sc);
			});
			Brand brand = brandMap.computeIfAbsent(s.brand(), n -> {
				Brand b = new Brand();
				b.setBrandName(n);
				return brands.save(b);
			});
			Product p = new Product();
			p.setName(s.name());
			p.setDescription(s.description());
			p.setPrice(s.price());
			p.setDiscount(s.discount());
			p.setStock(s.stock());
			p.setThumbnailImage(s.image());
			p.setBrand(brand);
			p.setSubCategory(sub);
			byName.put(s.name(), products.save(p));
		}
		for (String method : List.of("KBZPay", "WavePay", "AYA Pay")) {
			PaymentType t = new PaymentType();
			t.setPaymentTypeName(method);
			paymentTypes.save(t);
		}

		User customer = user("Aye Aye", "customer@aceshop.dev", "customer123", "USER");
		List<Product> all = List.copyOf(byName.values());
		order(customer, OrderService.SUCCESS, "KBZPay", all.get(0), 1, all.get(5), 2);
		order(customer, OrderService.SUCCESS, "WavePay", all.get(9), 1, all.get(0), 0);
		order(customer, OrderService.PENDING, "KBZPay", all.get(14), 1, all.get(20), 1);
		order(customer, OrderService.REJECTED, "AYA Pay", all.get(30), 3, all.get(0), 0);

		Contact hello = new Contact();
		hello.setName("Min Thu");
		hello.setEmail("minthu@example.com");
		hello.setSubject("Delivery to Mandalay");
		hello.setMessage("Hi! Do you deliver to Mandalay, and how long does it usually take?");
		contacts.save(hello);
		log.info("Seeded demo shop: {} products, demo customer customer@aceshop.dev", seed.size());
	}

	private User user(String name, String email, String password, String role) {
		User u = new User();
		u.setName(name);
		u.setEmail(email);
		u.setPassword(encoder.encode(password));
		u.setRole(role);
		return users.save(u);
	}

	/** Seeds an order with one or two lines (a quantity of 0 skips the second line). */
	private void order(User customer, String status, String method, Product a, int qa, Product b, int qb) {
		Address address = new Address();
		address.setName(customer.getName());
		address.setAddress1("No. 12, Bogyoke Aung San Road");
		address.setCity("Yangon");
		address.setState("Yangon Region");
		address.setCountry("Myanmar");
		address.setPostalCode("11181");
		address.setPhone("09 450 123 456");

		Payment payment = new Payment();
		payment.setPaymentType(method);
		payment.setStatus(status);
		payment.setTransactionId(String.valueOf(1_000_000_000L + (long) (Math.random() * 8_999_999_999L)));
		payment.setScreenshot("/images/qr-code.png");

		Order order = new Order();
		order.setOrderNumber("ACE-DEMO-" + (orders.count() + 1001));
		order.setStatus(status);
		order.setUser(customer);
		order.setAddress(address);
		order.setPayment(payment);
		Set<OrderProducts> lines = new LinkedHashSet<>();
		double total = deliveryFee;
		for (Object[] line : new Object[][] { { a, qa }, { b, qb } }) {
			Product p = (Product) line[0];
			int q = (Integer) line[1];
			if (q == 0) {
				continue;
			}
			OrderProducts item = new OrderProducts();
			item.setProduct(p);
			item.setQuantity(q);
			item.setTotalPrice(p.getDiscountPrice() * q);
			item.setOrderNumber(order.getOrderNumber());
			item.setOrder(order);
			lines.add(item);
			total += item.getTotalPrice();
		}
		order.setOrderProducts(lines);
		order.setTotalPrice(total);
		orders.save(order);
	}
}
