# ACE Shop

An online store for a Myanmar retailer, built with Spring Boot. Customers browse a catalog, check out, and pay by mobile wallet (KBZPay, WavePay, AYA Pay) by uploading a screenshot of their transfer. Staff review that proof in a back office, confirm or reject the order, and the customer is emailed at each step.

![Storefront](docs/screenshots/storefront.png)

## Try it

You need Docker. Then run:

```bash
docker compose up --build
```

| What | Where |
| --- | --- |
| Shop | http://localhost:8080 |
| Emails the app sends (order updates, password codes) | http://localhost:8025 |

The database starts with 50 products, 4 sample orders and two accounts:

| Role | Email | Password |
| --- | --- | --- |
| Customer | `customer@aceshop.dev` | `customer123` |
| Admin | `admin@aceshop.dev` | `admin123` |

To run without Docker, start MySQL on `localhost:3306` (user `root`, password `root`) and run `./mvnw spring-boot:run`.

Everything is configured with environment variables, and all of them are optional for the demo. Copy [`.env.example`](.env.example) to `.env` to set the first admin's login, send mail through real SMTP instead of Mailpit, store uploads on Cloudinary, or turn on PayPal at checkout with a sandbox `PAYPAL_CLIENT_ID`.

## What it does

**Customers**
- Browse by department and sub-category, search, and sort by price or newest
- Keep a cart that works before signing in
- Check out on one page: delivery address, payment method, transaction ID and screenshot
- Follow each order's status, see past payments and print an order slip
- Manage their profile and password, and reset a forgotten password with an emailed 6-digit code

**Back office**
- Dashboard: orders waiting for review, revenue, customers and out-of-stock products
- Order review: the payment screenshot next to the order, with confirm or reject
- Catalog management: products with photos, discounts and stock, plus departments, sub-categories and brands
- Payment methods, users and customer messages

| Checkout | Order review |
| --- | --- |
| ![Checkout](docs/screenshots/checkout.png) | ![Order review](docs/screenshots/order-review.png) |

| Shop | My orders |
| --- | --- |
| ![Shop](docs/screenshots/shop.png) | ![My orders](docs/screenshots/orders.png) |

| Dashboard | Order details | Mobile |
| --- | --- | --- |
| ![Dashboard](docs/screenshots/dashboard.png) | ![Order](docs/screenshots/order.png) | ![Mobile](docs/screenshots/mobile.png) |

## How it's built

- **Spring Boot 3.5, Java 21**: Spring MVC with Thymeleaf server-side rendering, Spring Data JPA and Spring Security
- **MySQL 8** in production and H2 in tests
- **Mail**: Spring Mail with Thymeleaf email templates; [Mailpit](https://mailpit.axllent.org) catches mail locally
- **Images**: stored on local disk by default, or on Cloudinary when `CLOUDINARY_URL` is set
- **UI**: Bootstrap 5 plus a small custom design system in [`ace.css`](src/main/resources/static/app/css/ace.css). Order totals are shown as a receipt-style slip, the same format customers get from their wallet apps.

### Decisions worth a look

- **Prices come from the server.** The cart in the session holds only product IDs and quantities. Prices, discounts and stock are read from the database every time the cart is shown or an order is placed ([`CartService`](src/main/java/com/example/demo/service/CartService.java)).
- **Stock can't be oversold.** Placing an order reserves stock with a conditional `UPDATE ... WHERE stock >= qty`. If any line fails, the whole order rolls back. Rejecting an order returns its stock ([`OrderService`](src/main/java/com/example/demo/service/OrderService.java)).
- **Forms can't change who you are.** Signup, profile and password forms never bind `id` or `role`. Account changes always use the signed-in user, and the password-reset state lives on the server, tied to the email and the verified code, with an expiry and an attempt limit.
- **Records are private to their owner.** Customers get a 404 for an order, payment or slip that isn't theirs.
- **Uploads are images only.** Only JPG, PNG, WebP and GIF are accepted, so nobody can upload HTML or SVG and have it served from the site.
- **Email never blocks the shop.** If the mail server is down, the failure is logged, and orders and password resets still go through.

### Tests

```bash
./mvnw test
```

The tests run against the seeded demo shop. They cover each security rule above, stock reservation and release, and render every page as each role ([`PoSprojectApplicationTests`](src/test/java/com/example/demo/PoSprojectApplicationTests.java)).

## What changed from the original

The original project worked as a class demo but had problems that would matter in a real shop. In this rework:

- **Security**: anyone could reset any user's password, including the admin's, by posting a user ID. Signup accepted `role=ADMIN`. Profile and password forms could change other accounts. The cart trusted prices sent by the browser. Customers could open other customers' orders. Credentials were committed in the source. All of these are fixed and covered by tests.
- **Orders**: stock was never reduced, so items could be oversold, and a failed checkout left half-saved orders behind. Checkout now runs in one transaction that reserves stock.
- **Bugs**: several admin pages crashed on Linux because of upper/lower case in template paths, the user edit page always failed, and a corrupted copy of jQuery broke the delete buttons.
- **Performance**: every page loaded every product and order to build the header. It now runs a few small queries.
- **Design**: the storefront, checkout, account and sign-in pages were rebuilt, and the back office got a new shell. Checkout went from three pages to one, the cart works without JavaScript, and about 13 MB of unused theme files were removed.
- **Stack**: upgraded from Spring Boot 3.1 and Java 17 to Spring Boot 3.5 and Java 21, with Docker Compose, seed data and tests added.

## Known limitations

- PayPal amounts use a fixed exchange rate (2,100 Ks per US dollar) rather than a live rate.
- Payment screenshots are served by URL. The file names are random, but anyone with the link can open one.
- The demo admin login is public, so on a hosted demo anyone can change or delete data. Re-seed the database now and then.
- The department, brand and payment-method admin pages use the new look but keep their original layouts.

## Credits

This started as a team project: [ayeminaung010/POS_spring_boot](https://github.com/ayeminaung010/POS_spring_boot). <!-- TODO: add teammates' names --> I later reworked it on my own: I fixed the security and checkout bugs, redesigned the storefront and back office, upgraded the stack, and added the Docker setup, demo data and tests.

Product names, descriptions and photos come from [DummyJSON](https://dummyjson.com) and are for demonstration only.
