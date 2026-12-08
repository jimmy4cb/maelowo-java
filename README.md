# MaeLowo Foods

## Run locally

Use Java 21 and the Maven Wrapper from the project directory:

```powershell
.\mvnw.cmd spring-boot:run
```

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

The admin order pages are available at `/admin/orders`. They display order, customer, and item records when those records are created by a checkout workflow or another trusted integration. No sample orders are seeded. Updating an order status does not adjust stock; inventory integration will be added with the checkout/inventory workflow.

Customer records and order history are available under `/admin/customers`. Customer profiles are read-only and are populated from genuine checkout or trusted integration data; the dashboard customer count and recent activity use those records.

Inventory is managed at `/admin/inventory`. Stock-in, stock-out, and counted-quantity adjustments are recorded with an audit reason and administrator. Stock-outs cannot make inventory negative. The low-stock threshold defaults to 5 units and can be changed with `MAELOWO_LOW_STOCK_THRESHOLD`. Nonzero opening stock is recorded as an inventory movement, and later product edits cannot bypass the inventory ledger.

Payment records are displayed at `/admin/payments` when supplied by a trusted order/payment integration. The data model includes M-Pesa as a future payment method, but no live payment requests or credentials are configured. Dashboard revenue totals Paid records only; Pending, Failed, and Refunded amounts are excluded.

Reports are available at `/admin/reports`. Daily, weekly, monthly, and total revenue use Paid payment records; weeks run Monday to Sunday. Product rankings use item snapshots from delivered orders. Inventory and order summaries reflect current persisted records, and empty reports do not generate sample data.

Run the test suite with:

```powershell
.\mvnw.cmd clean test
```
