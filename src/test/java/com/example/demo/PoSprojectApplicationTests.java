package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.example.demo.daos.OrderRepository;
import com.example.demo.daos.ProductRepository;
import com.example.demo.daos.UserRepository;
import com.example.demo.model.Order;
import com.example.demo.model.Product;
import com.example.demo.model.User;
import com.example.demo.service.CartService;
import com.example.demo.service.OrderService;
import com.example.demo.service.UserOwnDetail;

/** Runs against the seeded demo shop in an in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
class PoSprojectApplicationTests {
	@Autowired MockMvc mvc;
	@Autowired UserRepository users;
	@Autowired ProductRepository products;
	@Autowired OrderRepository orders;
	@Autowired OrderService orderService;
	@Autowired PasswordEncoder encoder;

	UserOwnDetail as(String email) {
		return new UserOwnDetail(users.findByEmail(email));
	}

	Product inStock() {
		return products.findAll().stream().filter(p -> p.getStock() > 2 && p.hasDiscount()).findFirst().orElseThrow();
	}

	@Test
	void signupCannotChooseItsOwnRoleOrOverwriteAnotherAccount() throws Exception {
		int adminId = users.findByEmail("admin@aceshop.dev").getId();
		mvc.perform(post("/signup").with(csrf()).param("name", "Mallory").param("email", "mallory@example.com")
				.param("password", "secret1").param("confirmPassword", "secret1").param("role", "ADMIN")
				.param("id", String.valueOf(adminId))).andExpect(status().is3xxRedirection());

		assertThat(users.findByEmail("mallory@example.com").getRole()).isEqualTo("USER");
		assertThat(users.findById(adminId).orElseThrow().getEmail()).isEqualTo("admin@aceshop.dev");
	}

	@Test
	void passwordResetNeedsAVerifiedCodeFromTheSameSession() throws Exception {
		User admin = users.findByEmail("admin@aceshop.dev");
		mvc.perform(post("/auth/new-password").with(csrf()).param("id", String.valueOf(admin.getId()))
				.param("password", "hacked1").param("confirmPassword", "hacked1")).andExpect(status().isOk());
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/auth/sendOTP").with(csrf()).session(session).param("email", "admin@aceshop.dev"));
		mvc.perform(post("/auth/otp/confirm").with(csrf()).session(session).param("otpCode", "000000"));
		mvc.perform(post("/auth/new-password").with(csrf()).session(session).param("password", "hacked1")
				.param("confirmPassword", "hacked1"));

		assertThat(encoder.matches("admin123", users.findById(admin.getId()).orElseThrow().getPassword())).isTrue();
	}

	@Test
	void cartPricesComeFromTheDatabaseNotTheBrowser() throws Exception {
		Product p = inStock();
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/cart/add").with(csrf()).session(session).param("productId", String.valueOf(p.getId()))
				.param("quantity", "2").param("price", "1"));

		CartService.Summary cart = (CartService.Summary) mvc.perform(get("/cart").session(session)).andReturn()
				.getModelAndView().getModel().get("cart");
		assertThat(cart.total()).isEqualTo(p.getDiscountPrice() * 2 + 5000);
		assertThat(p.getDiscountPrice()).isLessThan(p.getPrice());
	}

	@Test
	void customersCannotOpenSomeoneElsesOrder() throws Exception {
		Order theirs = orders.findAll().get(0);
		mvc.perform(post("/signup").with(csrf()).param("name", "Snoop").param("email", "snoop@example.com")
				.param("password", "secret1").param("confirmPassword", "secret1"));
		UserOwnDetail snoop = as("snoop@example.com");

		for (String url : new String[] { "/orderhistory/detail/", "/paymenthistory/detail/", "/user/order/slip/" }) {
			mvc.perform(get(url + theirs.getId()).with(user(snoop))).andExpect(status().isNotFound());
		}
		mvc.perform(get("/orderhistory/detail/" + theirs.getId()).with(user(as("customer@aceshop.dev"))))
				.andExpect(status().isOk());
	}

	@Test
	void checkoutReservesStockAndRejectingGivesItBack() throws Exception {
		Product p = inStock();
		int before = p.getStock();
		MockHttpSession session = new MockHttpSession();
		UserOwnDetail customer = as("customer@aceshop.dev");
		mvc.perform(post("/cart/add").with(csrf()).session(session).param("productId", String.valueOf(p.getId()))
				.param("quantity", "2"));
		mvc.perform(multipart("/cart/checkout")
				.file(new MockMultipartFile("screenshot", "pay.png", "image/png", new byte[] { 1, 2, 3 }))
				.with(csrf()).with(user(customer)).session(session).param("name", "Aye").param("phone", "09 1")
				.param("address1", "Street").param("city", "Yangon").param("state", "Yangon").param("country", "Myanmar")
				.param("postalCode", "11181").param("paymentType", "KBZPay").param("transactionId", "123456"))
				.andExpect(status().is3xxRedirection());

		assertThat(products.findById(p.getId()).orElseThrow().getStock()).isEqualTo(before - 2);
		Order placed = orders.findTop6ByOrderByCreatedTimeDesc().stream()
				.filter(o -> o.getStatus().equals(OrderService.PENDING) && o.getPayment().getTransactionId().equals("123456"))
				.findFirst().orElseThrow();
		assertThat(placed.getTotalPrice()).isEqualTo(p.getDiscountPrice() * 2 + 5000);

		orderService.reject(placed.getId());
		assertThat(products.findById(p.getId()).orElseThrow().getStock()).isEqualTo(before);
	}

	@Test
	void uploadsMustBeImages() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/cart/add").with(csrf()).session(session).param("productId", String.valueOf(inStock().getId())));
		mvc.perform(multipart("/cart/checkout")
				.file(new MockMultipartFile("screenshot", "x.html", "text/html", "<script>".getBytes()))
				.with(csrf()).with(user(as("customer@aceshop.dev"))).session(session).param("name", "Aye")
				.param("phone", "09 1").param("address1", "Street").param("city", "Yangon").param("state", "Yangon")
				.param("country", "Myanmar").param("postalCode", "1").param("paymentType", "KBZPay")
				.param("transactionId", "999")).andExpect(status().isOk()); // re-renders checkout with an error
		assertThat(orders.findAll()).noneMatch(o -> o.getPayment().getTransactionId().equals("999"));
	}

	@Test
	void everyPageRendersForTheRightPeople() throws Exception {
		int productId = inStock().getId();
		int orderId = orders.findAll().get(0).getId();
		for (String url : new String[] { "/", "/shop", "/shop?sort=price-asc&q=phone", "/shop?cat=1", "/shop?sub=1",
				"/shop/detail/" + productId, "/cart", "/contact", "/login", "/signup", "/auth/forgotPassword" }) {
			mvc.perform(get(url)).andExpect(status().isOk());
		}
		UserOwnDetail customer = as("customer@aceshop.dev");
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/cart/add").with(csrf()).session(session).param("productId", String.valueOf(productId)));
		mvc.perform(get("/cart").session(session)).andExpect(status().isOk());
		mvc.perform(get("/cart/checkout").with(user(customer)).session(session)).andExpect(status().isOk());
		for (String url : new String[] { "/user/profile", "/user/changepassword", "/user/orderhistory",
				"/user/paymenthistory", "/orderhistory/detail/" + orderId, "/paymenthistory/detail/" + orderId,
				"/user/order/slip/" + orderId }) {
			mvc.perform(get(url).with(user(customer))).andExpect(status().isOk());
		}
		UserOwnDetail admin = as("admin@aceshop.dev");
		for (String url : new String[] { "/admin/home", "/order/all", "/order/pending", "/order/success",
				"/order/reject", "/order/detail/" + orderId, "/payment/all", "/payment/pending", "/product",
				"/product/add", "/product/edit/" + productId, "/product/details/" + productId, "/product/discount",
				"/product/outofstock", "/category", "/category/add", "/subcategory", "/subcategory/add", "/brand",
				"/brand/add", "/paymenttype", "/paymenttype/add", "/manageuser", "/manageuser/add",
				"/contactmessage", "/account/profile", "/account/changePassword" }) {
			mvc.perform(get(url).with(user(admin))).andExpect(status().isOk());
		}
		mvc.perform(get("/admin/home").with(user(customer))).andExpect(status().isForbidden());
		mvc.perform(get("/product/edit/999999").with(user(admin))).andExpect(status().isNotFound());
	}
}
