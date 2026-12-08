# MaeLowo Foods

## Run locally

Use Java 21 and the Maven Wrapper from the project directory:

```powershell
.\mvnw.cmd spring-boot:run
```

The default database settings are for local development. They can be overridden with `MAELOWO_DB_URL`, `MAELOWO_DB_USERNAME`, and `MAELOWO_DB_PASSWORD`. Do not use the local database defaults in production.

For production, configure those three environment variables and activate the `prod` profile with `SPRING_PROFILES_ACTIVE=prod`. The production profile requires explicit database credentials, validates rather than modifies the schema, disables SQL statement logging, and marks the session cookie secure for HTTPS. Ensure the database schema is provisioned and backed up before enabling this profile; a reviewed migration process is still to be added before new production schema changes.

The admin area uses environment-provided credentials; no admin password is stored in the repository. Set both variables before starting the application. The password must be at least 12 characters and no more than 72 UTF-8 bytes. In PowerShell, enter it without echoing it:

```powershell
$env:MAELOWO_ADMIN_USERNAME = Read-Host "Admin username"
$securePassword = Read-Host "Admin password" -AsSecureString
$passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:MAELOWO_ADMIN_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    .\mvnw.cmd spring-boot:run
}
finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    Remove-Item Env:\MAELOWO_ADMIN_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:\MAELOWO_ADMIN_USERNAME -ErrorAction SilentlyContinue
}
```

Open `http://localhost:8080/admin`; the application redirects unauthenticated visitors to the sign-in page. Admin access stays disabled until both environment variables are set.

## Order management

The admin order pages are available at `/admin/orders`. Guest checkout creates real order, customer, item, and pending manual-payment records; no sample orders are seeded. Orders reserve stock at submission. Cancelling a pre-dispatch order returns linked product quantities to inventory and cancels pending payment records. Dispatched or delivered orders cannot be cancelled, and paid orders require a recorded refund before cancellation.

Customer records and order history are available under `/admin/customers`. Customer profiles are read-only and are populated from genuine checkout or trusted integration data; the dashboard customer count and recent activity use those records.

Inventory is managed at `/admin/inventory`. Stock-in, stock-out, and counted-quantity adjustments are recorded with an audit reason and administrator. Stock-outs cannot make inventory negative. The low-stock threshold defaults to 5 units and can be changed with `MAELOWO_LOW_STOCK_THRESHOLD`. Nonzero opening stock is recorded as an inventory movement, and later product edits cannot bypass the inventory ledger.

Payment records are displayed at `/admin/payments`. Guest checkout records a Pending manual-arrangement payment; payment confirmation remains read-only and must come from a trusted integration. The data model includes M-Pesa as a future payment method, but no live payment requests or credentials are configured. Dashboard revenue totals Paid records only; Pending, Failed, Refunded, and Cancelled amounts are excluded.

Reports are available at `/admin/reports`. Daily, weekly, monthly, and total revenue use Paid payment records; weeks run Monday to Sunday. Product rankings use item snapshots from delivered orders. Inventory and order summaries reflect current persisted records, and empty reports do not generate sample data.

The public product API exposes active products only and returns a limited product response; exact stock counts and persistence-only fields are not public API data.

## Public shop

The public catalogue is available at `/shop`. It searches active products by name, SKU, description, or category and supports category, minimum/maximum price, and sort filters with pagination. Product details are available at `/products/{id}` for active products only. Catalogue prices, descriptions, categories, and stock status come from stored product records; missing product information is not filled with sample data.

The public cart uses the browser session. Guest checkout requires a name and phone number, accepts an optional email, and currently supports pickup at Tom Mboya Estate, Kisumu only. It submits a Pending order, records a Pending manual-arrangement payment, and deducts stock in the same transaction. No payment is collected online and live M-Pesa is not enabled. Each guest order creates a customer record; guest orders are not automatically merged into an existing customer profile.

Customer accounts are available at `/account/login` and `/account/register`. They use BCrypt password hashes and a separate `CUSTOMER` role; administrator access remains isolated. Registration creates a customer profile, signed-in checkouts reuse that profile and link orders to the account, and the account page shows its 50 most recent orders. Guest checkouts remain available, but past or future guest orders are not automatically linked to an account. Email verification and password recovery are not configured.

Order item snapshots now include an optional product ID so stock can be restored on eligible cancellations. Before deploying with the production profile (`ddl-auto=validate`), apply reviewed migrations for nullable `product_id` on `customer_order_items`, the `customer_accounts` table and its required unique customer-profile foreign key, and nullable `customer_account_id` on `customer_orders`; production schema migrations are not run automatically.

Run the test suite with:

```powershell
.\mvnw.cmd clean test
```
