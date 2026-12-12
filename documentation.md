# Inkwell Books Documentation

## Introduction
Inkwell Books is an online bookstore that connects authors, publishers and customers. Authors and publishers manage their books and follow their sales. Customers browse, buy and keep a personal library where they track their reading. Admins manage accounts, books and orders.

## Problem Statement
Traditional bookstores face challenges in the digital age, including limited physical space, geographical constraints, and inefficient inventory management. Inkwell Books addresses these challenges by providing:

1. A digital platform accessible from anywhere
2. Direct connection between authors, publishers, and readers
3. Efficient book management and purchasing system
4. Role-based access control for different user types
5. Personalized user experiences based on roles

## Database Design (ERD)

The schema has 13 tables. `schema.sql` creates any that are missing on startup, and adds the
columns that later versions introduced (`my_book.price_paid`, `author_profile.bio`, `book.pages`),
so an older database is upgraded in place without losing data.

### Entity Relationship Diagram
```
                         +-------------+        +------------+
                         |    role     |        | user_roles |
                         +-------------+        +------------+
                         | name (PK)   |<-------| role_name  |
                         +-------------+        | user_id    |---+
                                                +------------+   |
+------------------------+       +-------------+                 |
| password_reset_request |       |    user     |<----------------+
+------------------------+       +-------------+
| id (PK)                |       | id (PK)     |
| user_id (FK, unique)   |------>| username    |
| requested_at           |       | name        |
| note                   |       | password    |  (BCrypt hash)
+------------------------+       +-------------+
                                  ^     ^     ^      each profile shares its user's id (1:1)
             +--------------------+     |     +---------------------+
   +-----------------+   +-------------------+   +------------------+
   | author_profile  |   | publisher_profile |   | customer_profile |
   +-----------------+   +-------------------+   +------------------+
   | id (PK, FK)     |   | id (PK, FK)       |   | id (PK, FK)      |
   | address, phone  |   | address, phone    |   | address, phone   |
   | bio             |   | company_name      |   +------------------+
   +-----------------+   +-------------------+     |  |  |  |
            ^ 1:N                 ^ 1:N            |  |  |  |
            |                     |                |  |  |  |
          +---------------------------+            |  |  |  |
          |           book            |            |  |  |  |
          +---------------------------+            |  |  |  |
          | id (PK)                   |            |  |  |  |
          | title, description        |            |  |  |  |
          | price, quantity (stock)   |            |  |  |  |
          | published_date, pages     |            |  |  |  |
          | author_id, publisher_id   |            |  |  |  |
          +---------------------------+            |  |  |  |
             ^       ^        ^      ^             |  |  |  |
             |       |        |      |             |  |  |  |
   +-----------+ +---------+ +------------+ +------------------+
   | cart_item | | my_book | | order_item | | reading_progress |
   +-----------+ +---------+ +------------+ +------------------+
   | customer  | | customer| | order_id   | | customer, book   |
   | book      | | book    | | book_id    | | status           |
   | quantity  | | price_  | | title      | | current_page     |
   +-----------+ |  paid   | | quantity   | | updated_at       |
                 +---------+ | unit_price | +------------------+
                             +------------+
                                   | N:1
                             +--------------+
                             |  book_order  |
                             +--------------+
                             | id (PK)      |  shown as IR-000042
                             | customer_id  |
                             | placed_at    |
                             | total        |
                             +--------------+
```

### Entity Descriptions

1. **User** (`user`): sign-in details shared by every role.
   - Attributes: id, username (unique), name, password (BCrypt hash only; the plain password is never stored).
   - Relationships: many-to-many with Role through `user_roles`; one-to-one with the profile for its role.

2. **Role** (`role`): ROLE_ADMIN, ROLE_CUSTOMER, ROLE_AUTHOR or ROLE_PUBLISHER.

3. **AuthorProfile** (`author_profile`): id (same as the user's), address, phone, bio. One author has many books.

4. **PublisherProfile** (`publisher_profile`): id, address, phone, company name. One publisher has many books.

5. **CustomerProfile** (`customer_profile`): id, address, phone. One customer has many cart items, library entries, orders and reading-progress rows.

6. **Book** (`book`): title, description, price, quantity (copies in stock), published date and page count.
   - Many-to-one with AuthorProfile and with PublisherProfile.
   - A published date in the future means the book is announced but can't be bought until that day.
   - A book that appears in any library or order can't be deleted (`ON DELETE RESTRICT`), so receipts stay complete.

7. **CartItem** (`cart_item`): a book in a customer's cart, with the number of copies. One row per customer and book.

8. **MyBook** (`my_book`): one copy in a customer's library, with the price paid at checkout.

9. **BookOrder** (`book_order`): one checkout, with the customer, the time it was placed and the total. Its number is shown as `IR-` plus six digits.

10. **OrderItem** (`order_item`): one line of an order: the book, number of copies and unit price.
    - The title and price are copied at checkout, so a receipt never changes when the book is edited later.
    - Sales figures are counted from these lines.

11. **ReadingProgress** (`reading_progress`): a customer's status for an owned book (not started, reading, finished) and the bookmarked page. One row per customer and book.

12. **PasswordResetRequest** (`password_reset_request`): a "forgot password" request waiting for an admin, with an optional note. At most one per user; it is removed when the password is changed.

## Sample Data

`data.sql` adds these rows the first time the app starts (`INSERT IGNORE`, so later runs change nothing).

### Users
| id | username | name | role | profile |
|----|----------|------|------|---------|
| 1 | admin | System Administrator | ROLE_ADMIN | (none) |
| 2 | author | Alice Author | ROLE_AUTHOR | author_profile 2 |
| 3 | publisher | Bob Publisher | ROLE_PUBLISHER | publisher_profile 3 (ABC Publishing House) |
| 4 | customer | Carol Customer | ROLE_CUSTOMER | customer_profile 4 |

Passwords are stored as BCrypt hashes. The demo passwords for local development are listed in README.md.

### Books
| id | title | price | quantity | published_date | author_id | publisher_id |
|----|-------|-------|----------|----------------|-----------|--------------|
| 1 | The Great Adventure | 19.99 | 10 | 2023-01-15 | 2 | 3 |
| 2 | Mystery of the Lost Key | 15.99 | 5 | 2023-03-20 | 2 | 3 |

Carts, libraries, orders and reading progress start empty and fill up as the demo customer uses the store.

### Example: one checkout
Carol buys one copy of each book from her cart. The store then holds:

| table | rows added |
|-------|-----------|
| book_order | id 1, customer 4, total 35.98 (shown as IR-000001) |
| order_item | (order 1, book 1, "The Great Adventure", 1 × 19.99), (order 1, book 2, "Mystery of the Lost Key", 1 × 15.99) |
| my_book | (customer 4, book 1, paid 19.99), (customer 4, book 2, paid 15.99) |
| book | quantity of book 1 drops to 9, of book 2 to 4 |
| cart_item | Carol's rows are deleted |

All of this happens in one transaction: if any book is out of stock or not yet released, nothing is saved.

## Application Architecture (MVC)

Inkwell Books follows the Model-View-Controller (MVC) pattern, with a service layer between
the controllers and the database. All code is under `src/main/java/com/inkwell/bookshop`.

```
Browser ──HTTP──> Spring Security ──> Controller ──> Service ──> Repository ──> MySQL
                  (sign-in, roles,      (request,     (rules,      (Spring Data
                   CSRF, headers)        model, view)  transactions) JPA)
                                             │
                                             └──> Thymeleaf template ──HTML──> Browser
```

### Model (`model`)
- JPA entities, one per table (see the ERD above).
- `Book.isReleased(today)` and `Book.isAvailable(today)` decide whether a book can be bought.

### View (`src/main/resources/templates`)
- Thymeleaf templates in folders by area: `auth`, `catalog`, `customer`, `orders`, `owner`, `account`, `admin`.
- `fragments/layout.html` holds the shared head, header, footer, alerts, book cards, price and badge parts.
- `static/css/style.css` (design tokens at the top) and `static/js/main.js`.
  - The script handles confirmation dialogs, toasts with Undo, busy buttons, the mobile menu, printing and the `/` shortcut.
  - There are no inline scripts or styles, so the Content Security Policy can block them.

### Controller (`controller`)
| Controller | Handles |
|---|---|
| HomeController | Home, about, help |
| AuthController | Sign in, register, forgot password |
| DashboardController | Sends each user to their own dashboard |
| CatalogController | Public browse and search, book, author and publisher pages |
| CustomerController | Customer dashboard, cart, checkout, Buy now, library, reading progress, orders and receipts |
| BookOwnerController | Shared by AuthorController and PublisherController: dashboard with sales, add, edit and delete books, profile |
| AdminController | Admin dashboard, users (search, add, edit, delete), all books, all orders, password requests |
| GlobalModelAttributes, ErrorMessages | The cart count in the header, and shared error wording |

### Service layer (`service`)
Business rules and transactions live here, so controllers stay thin.

| Service | Responsibility |
|---|---|
| CartService | Add, change, remove and restore cart items, with stock and release-date checks |
| CheckoutService | Turns the cart (or a Buy now) into an order in one transaction |
| OrderService | Order history and receipts, with access checks |
| LibraryService | The customer's library, grouped by book |
| ReadingService | Reading status and bookmarks |
| RecommendationService | Books by authors and publishers the customer already reads |
| SalesService | Copies sold, revenue and readers per author or publisher, from order lines |
| BookService, BookManagementService | Catalogue search and the add, edit and delete rules for owners |
| ProfileService, AccountService, UserService | Profiles, password changes, user administration |
| PasswordResetService | Forgot-password requests for admins |

Errors that a user can fix are thrown as `BusinessException`, and missing records as `NotFoundException`.
`config/GlobalExceptionHandler` turns them into friendly messages or the 404 page.

### Repository layer (`repository`)
- One Spring Data JPA interface per entity, for example BookRepository and BookOrderRepository.
- Custom queries use JPQL, such as the catalogue search and the sales totals.
- Entity graphs load related data in a single query, because the view has no open session (`open-in-view=false`).

### Configuration (`config`, `security`)
- **SecurityConfig:**
  - Role-based URL rules and form sign-in.
  - "Keep me signed in" (remember-me, 14 days).
  - CSRF protection, and security headers including the CSP.
- **TimeConfig** provides one `Clock`, so release dates and timestamps can be tested.
- **AppUserDetails** is the signed-in user, with their id and display name.

## User Interface (Wireframe and Actual UI)

The UI has an editorial "bookshop" style: a serif display face for headings, warm paper colours,
generated book covers and numbered sections. It is responsive from 375px phones to wide desktops,
and it was reviewed against Nielsen's 10 usability heuristics.

### Key UI Components

1. **Public pages**
   - Home page: a hero, new arrivals and how the store works.
   - Browse: search by title, author or publisher, sort, an in-stock filter and a price range. The address keeps the search, so it can be bookmarked.
   - Book page: availability ("In stock", "Only 2 left", "Coming 1 Mar 2027"), length and the author's bio.
   - Author and publisher pages, plus About and Help & FAQ.

2. **Authentication pages**
   - Sign in, with "Keep me signed in for 14 days".
   - Registration with role cards.
   - "Forgot password?" request.

3. **Customer interface**
   - Dashboard: Continue reading, Recommended for you, New arrivals and Recently viewed.
   - Cart: change copies, remove with Undo, checkout in a confirmation dialog. Buy now is on the book page.
   - Orders: history and printable receipts.
   - Library: reading status, bookmark page and progress bar.
   - Profile.

4. **Author and publisher interface**
   - Dashboard with copies sold, revenue and readers. Publishers also see their author roster.
   - Book list with a Sold column. Sold books show "Sold · can't delete" instead of a Delete button.
   - Add and edit form with page count and an optional future release date.
   - Profile; authors can add a public bio.

5. **Admin interface**
   - Dashboard with account counts, copies sold, revenue, recent orders, books running low and password requests.
   - Users: search, filter by role, add, edit (including setting a new password) and delete.
   - All books and all orders, with receipts.

### UI Design Elements
- One design system: colour, type, spacing and radius tokens at the top of `style.css`.
- Toasts confirm every action. Errors appear next to the field in plain language.
- Confirmation dialogs guard checkout and deletes.
- Busy buttons prevent double submits.
- Font Awesome icons, served by the app itself (no CDN).
- Accessible:
  - visible focus, a skip link and labelled controls;
  - a 4.5:1 text contrast;
  - reduced-motion support.

## Database Testing (CRUD Operations)

Each operation goes through a controller and a service. The same operations are covered by the
automated tests listed below.

### Create Operations
- Registering a user with their profile (AuthController, AccountService).
- Adding a book (BookOwnerController, BookManagementService).
- Adding to the cart (CustomerController, CartService).
- Checkout and Buy now, which create an order, its order items and library entries (CheckoutService).
- Saving a bookmark for the first time (ReadingService).
- Sending a forgot-password request (AuthController, PasswordResetService).
- An admin adding a user (AdminController, UserService).

### Read Operations
- Signing in (Spring Security, AppUserDetails).
- Browsing and searching books, and reading the book, author and publisher pages (CatalogController, BookService).
- Viewing the cart, library, orders and receipts (CustomerController).
- Sales figures and rosters (SalesService); recommendations (RecommendationService).
- The admin dashboard, user search and all orders (AdminController).

### Update Operations
- Updating a profile or bio, and changing a password (ProfileService, AccountService).
- Changing the copies in the cart (CartService).
- Editing a book's price, stock, date or pages (BookManagementService).
- Updating reading status and bookmark (ReadingService).
- An admin editing a user or setting a new password, which also closes any password request (UserService).
- Stock is reduced at checkout.

### Delete Operations
- Removing a cart item; Undo restores it (CartService).
- Removing one copy from the library (LibraryService).
- Deleting a book. This is refused once it has been bought, and the button is hidden (BookManagementService).
- Dismissing a password request (PasswordResetService).
- An admin deleting a user (AccountService).

### Testing Approach
The project has 59 automated tests, run with `mvnw test` against an in-memory H2 database, so no
MySQL server is needed:

| Class | Tests | Covers |
|---|---|---|
| WebTests | 23 | Pages render, access rules for every role, validation messages, security headers |
| ShopFlowTests | 14 | Cart, checkout, stock limits and the library |
| FeatureTests | 21 | Orders and receipts, Buy now, sales, scheduled books, reading progress, recommendations, author pages, password requests, remember-me, delete locks |
| InkwellApplicationTests | 1 | The application starts |

Every role's flows were also tested by hand in the browser against MySQL, at phone, tablet and
desktop widths.

## Tools Used

1. **Backend**
   - Java 17
   - Spring Boot 3.5 (Web, Security, Data JPA, Validation, DevTools)
   - Thymeleaf with the Spring Security extras
   - Maven, through the included Maven wrapper

2. **Frontend**
   - HTML5, CSS3 (custom properties, grid) and plain JavaScript; no framework
   - Font Awesome 6 (as a WebJar)

3. **Database**
   - MySQL 8 or MariaDB (XAMPP) in development
   - H2 in-memory for tests
   - Hibernate ORM through Spring Data JPA

4. **Testing**
   - JUnit 5, Spring MockMvc, Spring Security Test, AssertJ

5. **Version control**
   - Git
   - GitHub for repository hosting

6. **IDE**
   - Any Java IDE or editor: VS Code, Eclipse or Spring Tools, NetBeans, IntelliJ IDEA.
   - The project is a plain Maven project, and `.editorconfig` keeps formatting consistent. See README.md.

## Conclusion

Inkwell Books provides a complete solution for selling and reading books online. It implements:

1. Role-based access control for customers, authors, publishers and admins.
2. Secure authentication: BCrypt passwords, "Keep me signed in", CSRF protection and a strict Content Security Policy.
3. Book management for authors and publishers, including scheduled releases and sales figures.
4. A cart, checkout and Buy now that produce orders with printable receipts.
5. A personal library with reading status, bookmarks and progress.
6. Recommendations, public author and publisher pages, and search with filters.
7. Administration of users, books, orders and password requests.

The MVC architecture with a service layer keeps the rules in one place and easy to test. The
responsive UI follows Nielsen's usability heuristics. Future enhancements could include:

1. A real payment gateway (checkout currently records the purchase without taking payment).
2. Password reset by email instead of through an admin.
3. Reviews and ratings.
4. E-book files or previews that readers can open from their library.
5. Pagination for order histories and the admin lists (the catalogue is already paginated).

## References

1. Spring Framework Documentation: https://spring.io/projects/spring-framework
2. Spring Boot Documentation: https://spring.io/projects/spring-boot
3. Thymeleaf Documentation: https://www.thymeleaf.org/documentation.html
4. Spring Data JPA: https://spring.io/projects/spring-data-jpa
5. Spring Security: https://spring.io/projects/spring-security
6. Font Awesome: https://fontawesome.com/
7. Java Documentation: https://docs.oracle.com/en/java/
8. Nielsen, J. 10 Usability Heuristics for User Interface Design: https://www.nngroup.com/articles/ten-usability-heuristics/
9. EditorConfig: https://editorconfig.org/