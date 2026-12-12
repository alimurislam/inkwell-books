# Inkwell Books

An online bookstore built with Spring Boot, Thymeleaf and MySQL. It has four kinds of account:

| Role | Can do |
|------|--------|
| Customer | Browse, search and filter books; use a cart or **Buy now**; see orders and printable receipts; keep a library with reading status and bookmarks; get recommendations |
| Author | Add, edit and delete their books (with page count and a release date that can be in the future); see copies sold, revenue and readers; write a public bio |
| Publisher | Add, edit and delete publications for their authors; see sales and their author roster |
| Admin | Manage and search accounts, handle forgotten-password requests, see every order, store revenue and books running low, delete any book |

Everyone can read the public author and publisher pages, the help page, and the catalogue.

### Features at a glance

- **Orders and receipts.** Each checkout (or **Buy now**, which skips the cart) becomes an order
  such as `IR-000042`, with the title and price of every line kept as they were when bought.
  Receipts print cleanly.
- **Scheduled books.** A future publication date lists the book as "Coming 1 Mar 2027"; it can't
  be added to a cart or bought until that day.
- **Sales.** Author and publisher dashboards show copies sold, revenue and readers, and the books
  table has a "Sold" column. The admin dashboard shows orders, revenue, recent orders and low stock.
- **Reading.** In the library, each book has a status (not started, reading, finished) and a
  bookmark page; with a page count it shows a progress bar. The dashboard has "Continue reading"
  and "Recommended for you" (books by authors and publishers the customer already reads).
- **Accounts.** "Keep me signed in" for 14 days, and "Forgot password?": the store sends no email,
  so the request waits on the admin dashboard until an admin sets a new password.
- **Shortcuts.** Press `/` anywhere to jump to the book search.

## Requirements

- JDK 17 or newer
- MySQL 8 or MariaDB 10.6+ (for example XAMPP)
- Maven is not needed: use the included wrapper (`mvnw` / `mvnw.cmd`)

## Run it

1. Start MySQL and create the database:

   ```sql
   CREATE DATABASE onlinebookstore;
   ```

2. Start the app. The defaults connect to `localhost:3306` as `root` with an empty password.
   To use other settings, set environment variables first:

   ```powershell
   $env:DB_URL = "jdbc:mysql://localhost:3306/onlinebookstore?useSSL=false&serverTimezone=UTC"
   $env:DB_USERNAME = "bookstore"
   $env:DB_PASSWORD = "your-password"
   ```

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

3. Open <http://localhost:8080>.

On every startup `schema.sql` creates any missing tables and columns, and `data.sql` adds
the demo data if it isn't there yet. Existing data is never deleted, so an older database is
upgraded in place.

For "Keep me signed in" to survive restarts, set a secret first:

```powershell
$env:REMEMBER_ME_KEY = "a-long-random-string"
```

Without it the app picks a random key at startup and those sign-ins end when it restarts.

### Demo accounts (local development only)

| Username | Password |
|----------|----------|
| admin | admin123 |
| author | author123 |
| publisher | publisher123 |
| customer | customer123 |

Change or remove these before putting the app anywhere public.

## Open it in an IDE or editor

The project is a plain Maven project with no IDE files checked in, so any Java IDE can open it.
Each IDE builds its own settings from `pom.xml`, and `.editorconfig` gives them all the same
encoding, line endings and indentation.

| IDE or editor | How to open it |
|---|---|
| VS Code / Cursor | Open the folder and install the *Extension Pack for Java* and *Spring Boot Extension Pack*. Run `InkwellApplication` from the Spring Boot dashboard, or use the terminal. |
| Eclipse / Spring Tools | *File → Import → Maven → Existing Maven Projects*, then choose this folder. Run `InkwellApplication` as a *Spring Boot App*. |
| NetBeans | *File → Open Project* and choose this folder (it is recognised as a Maven project). |
| IntelliJ IDEA | *File → Open* and choose `pom.xml`, then *Open as Project*. |
| Any editor + terminal | Use the wrapper commands below. |

Whatever you use, set the project JDK to 17 or newer. The main class is
`com.inkwell.bookshop.InkwellApplication`.

Useful wrapper commands (use `./mvnw` on macOS or Linux):

| Command | What it does |
|---|---|
| `.\mvnw.cmd spring-boot:run` | Start the app on <http://localhost:8080> |
| `.\mvnw.cmd test` | Run the tests |
| `.\mvnw.cmd clean package` | Build `target/inkwell-books-0.0.1-SNAPSHOT.jar`; start it with `java -jar` |

## Tests

```powershell
.\mvnw.cmd test
```

Tests use an in-memory H2 database, so MySQL doesn't need to be running. There are 59 tests:

| Class | Covers |
|---|---|
| `WebTests` | Pages, access rules for every role, forms and validation, security headers |
| `ShopFlowTests` | Cart, checkout, stock, library and the rules that guard them |
| `FeatureTests` | Orders and receipts, Buy now, sales, scheduled books, reading progress, recommendations, author pages, password requests, remember-me, delete locks |
| `InkwellApplicationTests` | The application starts |

## Project layout

```
inkwell-books/
├── pom.xml                  Maven build: Spring Boot 3.5, Java 17
├── mvnw, mvnw.cmd, .mvn/    Maven wrapper (no Maven install needed)
├── .editorconfig            Shared editor settings for every IDE
├── .gitignore, .gitattributes
├── README.md                This file
├── LICENSE                  MIT License
├── documentation.md         Course documentation: ERD, architecture, UI, testing
└── src/
    ├── main/java/com/inkwell/bookshop/
    │   ├── InkwellApplication.java   Entry point
    │   ├── config/        SecurityConfig (roles, CSP, remember-me), GlobalExceptionHandler, TimeConfig (clock)
    │   ├── controller/    One controller per area:
    │   │                    Home, Auth (sign in, register, forgot password), Dashboard,
    │   │                    Catalog (books, author and publisher pages), Customer, Admin,
    │   │                    BookOwnerController shared by AuthorController and PublisherController
    │   ├── dto/           Forms with validation (BookForm, RegistrationForm, ...) and view data
    │   │                    (LibraryEntry, SalesSummary, RosterEntry, ...)
    │   ├── model/         JPA entities: User, Role, AuthorProfile, PublisherProfile, CustomerProfile,
    │   │                    Book, CartItem, MyBook, BookOrder, OrderItem, ReadingProgress, PasswordResetRequest
    │   ├── repository/    Spring Data JPA repositories, one per entity
    │   ├── security/      AppUserDetails (the signed-in user)
    │   └── service/       Business rules and transactions: Cart, Checkout, Order, Library, Reading,
    │                        Recommendation, Sales, Book, BookManagement, Profile, Account, User, PasswordReset
    ├── main/resources/
    │   ├── application.properties   Database, sessions, remember-me (all overridable by environment variables)
    │   ├── schema.sql               Creates missing tables and columns on startup
    │   ├── data.sql                 Demo accounts and books (added once)
    │   ├── static/                  css/style.css (design tokens at the top), js/main.js, favicon.svg
    │   └── templates/
    │       ├── fragments/layout.html   Shared head, header, footer, alerts, book cards, dialogs
    │       ├── home, about, help, error
    │       ├── auth/        login, register, forgot-password
    │       ├── catalog/     browse, book, author, publisher (public pages)
    │       ├── customer/    dashboard, cart, library, orders
    │       ├── orders/      receipt (shared by customers and admins)
    │       ├── owner/       dashboard, books, book-form (shared by authors and publishers)
    │       ├── account/     profile
    │       └── admin/       dashboard, users, user-new, user-edit, books, orders
    └── test/
        ├── java/com/inkwell/bookshop/   WebTests, ShopFlowTests, FeatureTests, support/TestData
        └── resources/application.properties   H2 settings for tests
```

## Main URLs

| URL | Page |
|-----|------|
| `/` | Home |
| `/books` | Browse and search (public) |
| `/books/{id}` | Book details (public) |
| `/dashboard` | Sends each user to their own dashboard |
| `/authors/{id}`, `/publishers/{id}` | Public author and publisher pages |
| `/help` | Help and FAQ (public) |
| `/forgot-password` | Ask an admin for a new password (public) |
| `/customer/cart`, `/customer/library` | Cart, and library with reading progress |
| `/customer/orders`, `/customer/orders/{id}` | Order history and receipts |
| `/author/books`, `/publisher/books` | Manage your titles, with copies sold |
| `/admin/users`, `/admin/books`, `/admin/orders` | Administration |

## License

Released under the [MIT License](LICENSE).
