# Bajimandi Dalal Management System
> **Phase 12: Customer Payment Management & Udhari Ledger (ग्राहक जमा पावती व उधारी खातेवही)**

A Windows desktop application tailored for an individual mandi dalal/commission agent (*Padmakar Jairamsa Banarase*) to digitize daily agricultural mandi operations, handwritten auction bills (Patti), farmer accounts, and customer credit (Udhari) with **100% offline capability**.

---

## 1. Technology Stack

- **Platform:** Java 17 LTS / Java 21 LTS
- **UI Framework:** JavaFX 17 (Controls, FXML, CSS)
- **Data Access:** Direct JDBC with MySQL Connector/J 8.3
- **Database Engine:** MySQL Community Server 8.x (Local offline installation)
- **Security:** Bcrypt (via jBCrypt 0.4) password hashing with work factor 12
- **Document Engine (Future Phases):** OpenPDF (LibrePDF 1.3.40)
- **Test Framework:** JUnit 5 (Jupiter 5.10.2)
- **Build & Dependency Management:** Apache Maven 3.9+
- **Primary IDEs:** IntelliJ IDEA Community / Ultimate or Apache NetBeans

---

## 2. Authentication & Application Flow

```text
Application Launch (BajimandiApplication)
          │
          ▼
Detect Existing Owner in `app_users`
          │
          ├──── [0 Accounts] ───► First-Time Owner Setup (initial-setup.fxml)
          │                                  │
          │                       (Sets up Owner Account)
          │                                  │
          │                                  ▼
          └──── [Account Exists] ─► Owner Login Screen (login.fxml)
                                             │
                                  (Validates Credentials)
                                             │
                                             ▼
                                     Establish Session (UserSession)
                                     Record Audit (LOGIN_SUCCESS)
                                             │
                                             ▼
                                     Main Layout (main-layout.fxml)
                                             │
                                             ▼
                                     Dashboard Overview (dashboard.fxml)
                                             │
                         [Settings] ─────────┴───────── [Logout]
                             │                             │
                             ▼                             ▼
                  Shop Settings & Security        Confirm Logout -> Clear Session
                  (shop-settings.fxml)            Record Audit (LOGOUT)
                  • Shop Details & Printing       Redirect to Login Screen
                  • Change Owner Password
```

### Security & Password Rules
- **No Hardcoded Passwords:** The system detects if an administrative account exists in `app_users`. If none exists, a one-time setup screen allows the owner to create their own username and password.
- **Bcrypt Work Factor 12:** All passwords are salted and hashed using Bcrypt. Plaintext passwords are never persisted to disk or stored in memory.
- **In-Memory Session (`UserSession.java`):** Holds only `userId`, `username`, `loginTime`, and active `ShopSettings`. Plaintext passwords and password hashes are **never** held in the session.
- **Strict Password Policy:** Minimum 10 characters, maximum 100 characters (mitigating hash DoS), with confirmation verification.
- **Fail-Safe Audit Logging (`audit_logs`):** Logs `INITIAL_OWNER_SETUP`, `LOGIN_SUCCESS`, `LOGOUT`, `PASSWORD_CHANGE`, and `UPDATE_SETTINGS`. Never records passwords or password hashes.

---

## 3. Package Structure

The codebase adheres strictly to layered architecture under `com.bajimandi.pjb`:

```text
com.bajimandi.pjb
│
├── BajimandiApplication.java         # Main JavaFX Application entry point & auth router
├── BajimandiLauncher.java            # Standard JVM launcher for non-modular execution
│
├── config
│   ├── AppConfig.java                # Immutable application settings manager
│   └── DatabaseConfig.java           # JDBC connectivity & non-root enforcement
│
├── controller
│   ├── StageManager.java             # Top-level window stage switcher (Login / Setup / Main)
│   ├── LoginController.java          # Owner login form with show/hide password toggle
│   ├── InitialSetupController.java   # First-time owner registration controller
│   ├── MainLayoutController.java     # Top-level layout, header clock, user profile & sidebar
│   ├── DashboardController.java      # Financial dashboard controller with async Task queries
│   ├── FarmerListController.java     # Farmer directory table, search, filters & pagination
│   ├── FarmerProfileController.java  # Farmer profile with 4 financial KPIs & running ledger
│   ├── FarmerFormDialogController.java # Add/Edit modal dialog with duplicate check warnings
│   ├── FarmerBillingController.java  # Farmer bills (Patti) directory, status/date filters & KPIs
│   ├── FarmerBillFormDialogController.java # Farmer bill creation, commodity entries & live calculation modal
│   ├── CommodityController.java      # Commodity master table, search, filters & deactivation
│   ├── CommodityFormDialogController.java # Add/Edit commodity modal dialog
│   ├── ExpenseCategoryController.java # Expense category master table, search, filters & deactivation
│   ├── ExpenseCategoryFormDialogController.java # Add/Edit expense category modal dialog
│   ├── ShopSettingsController.java   # Mandi shop details & billing prefix management
│   ├── ChangePasswordController.java # Owner password change controller with policy validation
│   ├── CustomerSaleListController.java # Customer sales directory table, KPIs, filters & actions
│   ├── CustomerSaleController.java   # Customer sale invoice modal, live calculations & override
│   ├── CustomerSaleDetailsDialogController.java # Read-only invoice details modal with cancellation
│   ├── CustomerPaymentHistoryController.java # Customer payments directory table, KPIs, filters & actions
│   ├── CustomerPaymentController.java # Customer payment entry dialog with manual invoice allocation
│   ├── CustomerPaymentDetailsDialogController.java # Read-only payment details modal with reversal
│   ├── CustomerLedgerController.java # Customer Udhari Ledger with 6 KPI cards & running balance
│   ├── PlaceholderController.java    # Reusable view controller for upcoming modules
│   ├── NavigationManager.java        # Single-page dynamic content view transition coordinator
│   ├── ViewType.java                 # Enum of 13 primary navigation views with metadata
│   └── WelcomeController.java       # Diagnostic controller
│
├── model                             # Domain entities with BigDecimal precision
│   ├── AppUser.java                  # User account entity (passwordHash protected from toString)
│   ├── ShopSettings.java             # Mandi shop metadata and bill prefix model
│   ├── AuditLog.java                 # System audit log entry model
│   ├── DashboardSummary.java         # Encapsulates 7 KPI metrics and master entity counts
│   ├── DateFilterOption.java         # Enum (TODAY, YESTERDAY, THIS_WEEK, THIS_MONTH, CUSTOM)
│   ├── RecentFarmerBill.java         # Recent farmer patti bills model with payment status
│   ├── RecentCustomerSale.java       # Recent customer invoice model with overdue detection
│   ├── OutstandingSummary.java       # Top outstanding farmer / customer balance ranking
│   ├── Farmer.java                   # Farmer model with financial totals and backward compat
│   ├── FarmerFinancialSummary.java   # Farmer KPI breakdown (Bills, Payments, Payable, Advance)
│   ├── FarmerLedgerItem.java         # Chronological ledger item with Debit, Credit & Running Balance
│   ├── FarmerBill.java               # Mandi bill header entity with status helpers & aggregations
│   ├── BillItem.java                 # Produce lot entry with line total math: (wt / 10) * rate
│   ├── BillExpense.java              # Mandi deduction entry (Hamali, Mapai, Freight, Slip, Adhat)
│   ├── CustomerSale.java             # Customer invoice entity with allocation and dynamic payment status
│   ├── CustomerSaleItem.java         # Customer sale line item with mandi math: (qty / 10) * rate
│   ├── CreditCheckResult.java        # Encapsulates credit check math, excess debt and headroom
│   ├── CustomerPayment.java          # Customer payment entity with active/reversed status & advance
│   ├── CustomerPaymentAllocation.java # Customer invoice allocation with remaining balance
│   ├── EligibleSaleInvoiceItem.java  # Eligible finalized invoice for manual payment allocation
│   ├── CustomerLedgerEntry.java      # Customer ledger item with Debit, Credit & Running Balance
│   ├── CustomerLedgerStatement.java  # Statement model with 6 KPI totals and entries list
│   ├── Commodity.java                # Commodity model with dual accessors, Marathi name & unit
│   ├── ExpenseCategory.java          # Expense category model with Marathi name & code formatting
│   ├── Customer.java
│   ├── MandiSetting.java
│   └── User.java & UserRole.java
│
├── dao                               # JDBC repositories & database operations
│   ├── CustomerSaleDAO.java & Impl   # Customer sales persistence, sequence generation, allocation summaries
│   ├── CustomerSaleItemDAO.java & Impl # Line item batch persistence, retrieval & transactional deletion
│   ├── FarmerBillDAO.java & Impl     # Bill persistence, atomic multi-table transaction, collision-safe seq
│   ├── BillItemDAO.java & Impl       # Line item batch persistence, retrieval & transactional deletion
│   ├── BillExpenseDAO.java & Impl    # Deduction batch persistence, retrieval & transactional deletion
│   ├── FarmerDao.java & Impl         # Farmer CRUD, duplicate checks, financial summary & ledger
│   ├── CommodityDao.java & Impl      # Commodity CRUD, case-insensitive duplicate check & usage check
│   ├── ExpenseCategoryDao.java & Impl # Expense category CRUD, duplicate check & usage check
│   ├── DashboardDAO.java & Impl      # Direct JDBC aggregate queries for KPIs & rankings
│   ├── AppUserDAO.java & Impl        # User account queries and password hash updates
│   ├── ShopSettingsDAO.java & Impl   # Single-record shop settings persistence
│   ├── AuditLogDAO.java & Impl       # Safe audit log insertion
│   ├── DatabaseInitializer.java      # Automated schema runner for 16 core tables
│   ├── DatabaseHealthChecker.java    # Comprehensive table & latency audit
│   ├── TransactionManager.java       # Atomic JDBC multi-statement transaction coordinator
│   ├── CustomerDao.java & Impl
│   ├── MandiSettingDao.java & Impl
│   └── UserDao.java & Impl
│
├── service
│   ├── CustomerSalesService.java     # Customer sales draft/finalization/cancel lifecycle & credit override
│   ├── CustomerSaleCalculationService.java # Pure mandi math: line total, gross, discount, projected debt
│   ├── FarmerBillingService.java     # Draft persistence, finalization, cancellation safety & audit logs
│   ├── BillCalculationService.java   # BigDecimal scale 2 HALF_UP math: line totals, gross, deductions, net
│   ├── FarmerService.java            # Registration, duplicate warnings, ledger math & deactivation
│   ├── CommodityService.java         # Validation, duplicate prevention, reference safety & audit logging
│   ├── ExpenseCategoryService.java   # Validation, duplicate prevention, reference safety & audit logging
│   ├── DashboardService.java         # Asynchronous financial metrics & period aggregation
│   ├── AuthenticationService.java    # Login, setup check, password change & audit rules
│   ├── ShopSettingsService.java      # Shop profile management & Indian mobile validation
│   ├── UserSession.java              # Thread-safe in-memory session manager
│   └── DatabaseMigrationService.java # Schema migration service
│
├── util
│   ├── CurrencyFormatter.java        # Indian numbering grouping format (₹ ##,##,##0.00)
│   ├── PasswordUtil.java             # Bcrypt password hashing, verification & policy check
│   ├── DateTimeUtil.java             # Indian date formatting (dd/MM/yyyy)
│   ├── FinancialCalculator.java      # Mandi per-10kg standard calculation formula
│   └── DatabaseConnectionTest.java   # Standalone CLI diagnostic runner
│
├── validation
│   ├── ValidationResult.java         # Immutable validation aggregator
│   ├── CustomerSaleValidator.java    # Customer invoice, commodity lines, positive rate/qty, discount limits
│   ├── BillValidator.java            # Produce line items, positive weight/rate, deduction limits & drafts
│   ├── FarmerValidator.java          # Indian mobile regex, name & village mandatory checks
│   ├── CommodityValidator.java       # Produce name, unit, Marathi name & description checks
│   ├── ExpenseCategoryValidator.java # Category name, Marathi name & description checks
│   ├── CustomerValidator.java
│   └── UserValidator.java
│
└── view (Classpath Resources in src/main/resources/com/bajimandi/pjb/view/)
    ├── css
    │   ├── main.css                  # Global base & header styling
    │   ├── sidebar.css               # Dark navy sidebar navigation styling
    │   └── components.css            # Reusable cards, buttons, tables, badges
    ├── fxml
    │   ├── login.fxml                # Centered owner login form with show/hide password
    │   ├── initial-setup.fxml        # One-time owner account creation form
    │   ├── main-layout.fxml          # Root application window layout
    │   ├── dashboard.fxml            # Demonstration dashboard view with 6 KPIs
    │   ├── customer-sales.fxml       # Customer sales directory table, 4 KPI cards & date filters
    │   ├── customer-sale-form-dialog.fxml # Add/Edit customer sale modal with line item math & override
    │   ├── customer-sale-details-dialog.fxml # Read-only customer invoice modal with cancellation
    │   ├── farmer-list.fxml          # Farmer directory table with search, filter, pagination
    │   ├── farmer-profile.fxml       # Farmer profile screen with 4 financial KPIs & ledger
    │   ├── farmer-form-dialog.fxml   # Modal Add/Edit dialog with duplicate check warnings
    │   ├── commodities.fxml          # Commodity master table with search, filter & KPIs
    │   ├── commodity-form-dialog.fxml # Add/Edit commodity modal dialog
    │   ├── expense-categories.fxml   # Expense category master table with search, filter & KPIs
    │   ├── expense-category-form-dialog.fxml # Add/Edit expense category modal dialog
    │   ├── shop-settings.fxml        # Shop details & embedded change password form
    │   ├── change-password.fxml      # Change password card
    │   └── placeholder.fxml          # Reusable placeholder view for upcoming modules
    └── images
        └── app-icon.png              # Desktop window icon
```

---

## 4. Shop Settings & Password Change

### Shop Settings Module
- Configured in `shop-settings.fxml` and accessed by clicking **Settings** on the left sidebar.
- Form fields:
  - **Shop Name**: e.g., *Padmakar Jairamsa Banarase Mandi Shop*
  - **Owner Name**: e.g., *Padmakar Jairamsa Banarase*
  - **Shop Number**: e.g., *Shop No. 12, APMC Yard*
  - **Mobile Number**: Validated for standard 10-digit Indian mobile numbers (starting with 6, 7, 8, or 9; supports `+91`).
  - **Business Address**: Market yard location details for document headers.
  - **Bill Prefix**: Customizable invoice prefix (e.g. `PJB-`, `BILL-`).
  - **Preferred Language**: English (`en`) or Marathi (`mr`).
- **Action Buttons**: `💾 Save Settings` and `↺ Reset Changes`.

### Change Password Module
- Included within `shop-settings.fxml` as a dedicated security card.
- Verifies current owner password against the stored bcrypt hash.
- Requires new password (minimum 10 characters) and password confirmation.
- Hashes and updates password in `app_users`.
- Audits the change in `audit_logs` without storing passwords or hashes.

---

## 5. Financial Dashboard & Real Accounting Engine

### Core Financial KPI Summary Cards
The dashboard displays 7 real-time financial metrics computed directly from MySQL `bajimandi_db`:

1. **Farmer Payable (Lifetime Balance)**: Cumulative net payable owed to all farmers ($\sum \text{finalized bills} - \sum \text{farmer payments}$).
2. **Customer Receivable (Lifetime Balance)**: Cumulative credit outstanding across all customers ($\text{opening balance} + \sum \text{finalized sales} - \sum \text{customer receipts}$).
3. **Period Farmer Sales / Arrivals**: Net farmer patti total for the selected time filter.
4. **Period Customer Sales**: Total buyer purchases for the selected time filter.
5. **Period Expenses**: Mandi commissions, coolie/hamali, and transport expenses deducted on bills in the selected period.
6. **Period Collections**: Payments received from customers in the selected period.
7. **Period Farmer Payments**: Disbursements paid to farmers in the selected period.

### Accounting Integrity Rules
- **Status Filter**: Only `FINALIZED` bills and sales are included in financial calculations; `DRAFT` and `CANCELLED` records are strictly excluded.
- **Advance Balance Isolation**: Farmer advances ($\text{payments} > \text{bills}$) and customer advances ($\text{receipts} > \text{sales}$) are computed per-party in subqueries. An advance paid to one farmer never improperly offsets an unpaid balance owed to another.
- **Indian Rupee Formatting (`CurrencyFormatter.java`)**: Deterministic grouping adhering to the Indian numbering system (`₹ 1,00,000.00` instead of Western `₹ 100,000.00`).
- **Asynchronous UI Execution**: All database queries execute on background worker threads via `javafx.concurrent.Task`. The JavaFX Application Thread remains completely responsive during heavy aggregation queries.

### Operational Tables & Quick Actions
- **Recent Farmer Bills**: Displays Bill No, Farmer Name, Bill Date, Net Amount, and Payment Status (`PAID`, `PARTIAL`, `UNPAID`).
- **Recent Customer Sales**: Displays Invoice No, Customer Name, Sale Date, Net Total, and Payment Status with Overdue indicators.
- **Top 5 Farmer Payables & Customer Receivables**: Highlights largest outstanding balances for immediate credit recovery and disbursement tracking.
- **6 Direct Quick Actions**: Single-click access to *Add Farmer*, *Create Farmer Bill*, *Farmer Payment*, *Add Customer*, *Customer Sale*, and *Collect Udhari*.

---

## 6. Farmer Management Module (Phase 6)

### Farmer Registration & Validation
- **Registration Modal (`farmer-form-dialog.fxml`)**: Simple, fast data entry optimized for mandi transactions with Farmer Name, Mobile Number, Village, Address, Notes, and Status.
- **Auto Farmer Code**: Automatically assigns unique identifier `F%04d` (e.g., `F0001`, `F0002`).
- **Duplicate Prevention Warning**: Checks if a farmer with the same mobile or similar name already exists, showing an amber warning banner with matching farmer details and requiring explicit user confirmation without blocking valid shared family numbers.
- **Mandatory Field Enforcement**: Name (max 150 chars) and Village (max 100 chars) required; Indian mobile validated via regex (`^[6-9]\d{9}$`).

### Farmer Directory & List Screen (`farmer-list.fxml`)
- **Real-Time Data Table**: Farmer Code, Name, Mobile, Village, Finalized Bills Count, Total Payable, Total Paid, Outstanding Balance, and Status Badge.
- **Dynamic Search & Filters**: Search instantly across name, village, mobile, or ID. Filter by `All Farmers`, `Active Only`, or `Inactive Only`.
- **Flexible Sorting**: Sort by `Name (A-Z)`, `Newest Registration`, or `Highest Outstanding Balance`.
- **Pagination & Performance**: Configurable page size (25, 50, 100) with previous/next controls, running on background daemon threads via `javafx.concurrent.Task`.
- **Action Buttons**: View Profile, Edit Details, and Deactivate/Reactivate controls on each row. Double-clicking any row opens the Farmer Profile.

### Farmer Profile & Chronological Ledger (`farmer-profile.fxml`)
- **Personal Details Card**: ID, registration timestamp, mobile, residential village, address, and special notes.
- **4 Financial KPI Cards**:
  1. *Total Bills Amount*: Cumulative finalized produce bills net payable.
  2. *Total Payments Disbursed*: Sum of cash, UPI, and bank transfer disbursements.
  3. *Outstanding Payable*: Net amount currently owed to farmer ($\max(0, \text{bills} - \text{payments})$).
  4. *Unallocated Advance*: Unallocated credit paid to farmer ($\max(0, \text{payments} - \text{bills})$).
- **Chronological Transaction History (Account Ledger)**:
  - Union of finalized bills and valid payments ordered chronologically.
  - Columns: Date (`dd/MM/yyyy`), Type (`BILL` / `PAYMENT`), Ref No, Description, Debit (Disbursed ₹), Credit (Bill ₹), and Running Balance (₹).
  - Date range filtering (`From Date` and `To Date` pickers) and Transaction Type filtering (`All`, `Bills Only`, `Payments Only`).
  - Running balance calculation: $\text{Balance}_{n} = \text{Balance}_{n-1} + \text{Credit} - \text{Debit}$.
  - Ledger summary footer with Total Debits, Total Credits, and Net Balance.

### Deactivation Safety & Financial Integrity Rules
- **Balance Safety Check**: Prevents deactivating a farmer if an unresolved balance exists (`outstandingPayable > 0` or `advance > 0`) unless the owner explicitly confirms via warning dialog.
- **Permanent History Preservation**: Deactivation sets `status = 'INACTIVE'`; never deletes finalized bills, payments, or ledger transactions.
- **New Bill Creation Restriction**: Inactive farmers cannot have new bills created until reactivated.
- **Audit Logging**: Logs `FARMER_CREATED`, `FARMER_UPDATED`, `FARMER_DEACTIVATED`, and `FARMER_REACTIVATED` in `audit_logs` with user ID, module name `FARMER_MANAGEMENT`, record ID, and old/new JSON payloads.

---

## 7. Build and Test Instructions

All builds and tests execute using standard Maven:

```bash
# Compile source files and verify all FXML/CSS resources
mvn compile

# Run all 132 JUnit 5 unit tests
mvn test

# Package into standalone JAR
mvn package -DskipTests

# Run the JavaFX Application via JavaFX Maven Plugin
mvn javafx:run
```

---

## 8. Verification Checklist

### Phase 4 Verification (Owner Authentication & Settings)
- [x] Owner login with show/hide password toggle and Bcrypt work factor 12.
- [x] First-time setup auto-detection and registration.
- [x] Thread-safe in-memory `UserSession` (credentials strictly excluded).
- [x] Mandi shop settings with Indian mobile validation and customizable bill prefix.
- [x] In-app owner password change card with minimum 10-char policy.
- [x] Audit logging in `audit_logs` without credential exposure.

### Phase 5 Verification (Dashboard & Real Financial Overview)
- [x] 7 real financial KPI summary cards with direct JDBC SQL aggregates.
- [x] Strict Mandi math with per-farmer and per-customer advance isolation.
- [x] Date filter engine (Today, Yesterday, This Week, This Month, Custom Date Range).
- [x] Indian currency formatting (`₹ ##,##,##0.00`).
- [x] Recent bills/sales tables and top debtor/creditor rankings.

### Phase 7 Verification (Commodity & Expense Management Modules)
- [x] **Commodity Master Management**:
  - Modal form (`commodity-form-dialog.fxml`) with Commodity Name (mandatory), Marathi Name (optional), Unit of Measure (mandatory dropdown with KG, BAG, QUINTAL, CRATE, etc.), Description (optional), and Status (`ACTIVE` / `INACTIVE`).
  - Auto commodity code generation (`C%04d`).
  - Validation via `CommodityValidator`: mandatory name & unit, max lengths (100 for names, 500 for description).
  - Case-insensitive duplicate name prevention (`commodityDao.existsByName`).
  - Commodities Directory (`commodities.fxml`): full table with ID, Name, Marathi Name, Unit, Description, Status badge, Created Date, Actions.
  - Search by name, Marathi name, ID; filter by status (`All`, `Active`, `Inactive`); sort by Name (A-Z) or Newest.
  - KPI Stat Strip: Total Commodities, Active for Billing, Inactive Commodities.
  - Safe deactivation & reactivation with confirmation dialog.
  - Reference safety: Prevents hard deletion when referenced in `bill_items` or `customer_sale_items`.
- [x] **Expense Category Management**:
  - Modal form (`expense-category-form-dialog.fxml`) with Category Name (mandatory), Marathi Name (optional), Description (optional), and Status (`ACTIVE` / `INACTIVE`).
  - Auto expense category code generation (`E%04d`).
  - Seeded default categories: Hamali, Vehicle Rent, Mapai, Vehicle Slip, Adhat Charges, Other Expenses.
  - Validation via `ExpenseCategoryValidator`: mandatory name, max length checks.
  - Case-insensitive duplicate name prevention (`expenseCategoryDao.existsByName`).
  - Expense Categories Screen (`expense-categories.fxml`): full table with ID, Name, Marathi Name, Description, Status badge, Created Date, Actions.
  - Search by name, Marathi name, ID; filter by status; sort by Name or Newest.
  - KPI Stat Strip: Total Categories, Active for Billing, Inactive Categories.
  - Safe deactivation & reactivation with confirmation dialog.
  - Reference safety: Prevents hard deletion when referenced in `bill_expenses`.
- [x] **Navigation & Layout Integration**:
  - Added `COMMODITIES` and `EXPENSE_CATEGORIES` to `ViewType.java` with complete metadata.
  - Updated sidebar navigation in `main-layout.fxml` and `MainLayoutController.java` under `MASTER DATA` section.
  - Dynamic routing and state caching in `NavigationManager.java`.
- [x] **Audit Trail**:
  - `COMMODITY_CREATED`, `COMMODITY_UPDATED`, `COMMODITY_DEACTIVATED`, `COMMODITY_REACTIVATED`, `COMMODITY_DELETED` logged under `COMMODITY_MANAGEMENT`.
  - `EXPENSE_CATEGORY_CREATED`, `EXPENSE_CATEGORY_UPDATED`, `EXPENSE_CATEGORY_DEACTIVATED`, `EXPENSE_CATEGORY_REACTIVATED`, `EXPENSE_CATEGORY_DELETED` logged under `EXPENSE_MANAGEMENT`.
- [x] **Testing & Packaging**:
  - **132 unit tests pass** with zero failures or errors (`mvn test`).
  - Standalone JAR successfully packaged: `bajimandi-management-system-1.0.0-SNAPSHOT.jar`.
- [x] **Farmer Registration**:
  - Modal form (`farmer-form-dialog.fxml`) with Name, Mobile, Village, Address, Notes, Status.
  - Auto farmer code generation (`F%04d`).
  - Validation: mandatory name & village, Indian mobile regex (`^[6-9]\d{9}$`).
  - Duplicate check warning banner without hard uniqueness blocking.
- [x] **Farmer Directory Screen**:
  - Full table with ID, Name, Mobile, Village, Bills Count, Total Payable, Total Paid, Balance, Status, Actions.
  - Search by name, mobile, village, ID.
  - Status filter (`All`, `Active`, `Inactive`) & Sort by Name, Newest, Outstanding.
  - Non-blocking pagination with 25, 50, 100 rows per page.
  - Double-click navigation to Farmer Profile.
- [x] **Farmer Profile & Financial Ledger**:
  - Personal info card with registration date and notes.
  - 4 Financial KPI summary cards (Total Bills, Total Paid, Outstanding Payable, Unallocated Advance).
  - Chronological account ledger table with Date, Type, Ref No, Description, Debit, Credit, Running Balance.
  - Date range and transaction type filtering.
  - Running balance accurately tracks cumulative net payable.
- [x] **Edit & Deactivation Rules**:
  - Edit farmer details with old/new audit logging.
  - Deactivation safety check warns and requires confirmation if unresolved financial balance exists.
  - Soft deactivation (`status = 'INACTIVE'`) preserving all history.
  - Bill creation prevented for inactive farmers (`canCreateBillForFarmer`).
  - Reactivation action restores active status.
- [x] **Audit Logging**:
  - Comprehensive audit trail in `audit_logs` for `FARMER_CREATED`, `FARMER_UPDATED`, `FARMER_DEACTIVATED`, `FARMER_REACTIVATED`.
- [x] **Phase 8 — Farmer Billing Module (Patti / शेतकरी पट्टी)**:
  - **Produce Arrival & Auction Entries**:
    - Multi-commodity bag entry modal (`farmer-bill-form-dialog.fxml`) with Commodity dropdown (active only), Bag Count ($\ge 0$), Net Weight in KG ($> 0$), Auction Rate per 10 KG ($\ge 0$).
    - Traditional mandi calculation formula: `Line Total = (Net Weight in KG / 10) * Auction Rate per 10 KG`.
    - Live real-time calculations using `BigDecimal` with scale 2 (`scale 3` for weight) and `RoundingMode.HALF_UP`.
  - **Mandi Expense Deductions**:
    - Multi-deduction entry with Expense Category dropdown (Hamali, Vehicle Rent, Mapai, Vehicle Slip, Adhat/Commission, Other), Amount ($\ge 0$), and optional Description.
    - One-click `+ Add Standard Deductions` shortcut button to auto-populate standard mandi charges.
  - **Live Financial Summary**:
    - Real-time live card displaying **Gross Produce Total (एकूण रक्कम)**, **Less: Total Deductions (एकूण कपात)**, and **Net Payable to Farmer (शेतकऱ्याला देय रक्कम)** in prominent bold green.
    - Dynamic status badge (`DRAFT`, `FINALIZED`, `CANCELLED`).
  - **Draft vs. Finalized Lifecycle**:
    - **Draft Mode**: Save or edit draft bills (`DRAFT`) without affecting farmer balance or ledger.
    - **Finalization**: Atomic multi-table JDBC transaction commits bill header, items, and deductions, locks status to `FINALIZED`, records `finalized_at`, and immediately increases farmer's payable balance and account ledger.
    - Finalized bills become permanently locked (read-only) with print action enabled.
  - **Cancellation Safety & Balance Protection**:
    - Finalized bills can be cancelled with mandatory reason recorded in notes.
    - Blocks cancellation if payments have already been allocated to the bill (`payment_allocations`).
    - Cancelled bills are excluded from farmer payable liabilities and ledger totals.
  - **Collision-Safe Bill Numbering**:
    - Unique sequence strategy using `<bill_prefix><YYYYMM>-<0001>` (e.g. `PJB-202611-0001`).
  - **Farmer Bills Directory Screen (`farmer-bills.fxml`)**:
    - Directory table showing Bill No, Date, Farmer & Village, Bags, Weight, Gross Total, Expenses Total, Net Payable, Status badge, Actions (`View`, `Edit`, `Cancel`, `Delete`, `Print`).
    - Search by bill no, farmer name, notes; filter by status and farmer; date range pickers (`dpFromDate`, `dpToDate`).
    - 4 Mini KPI cards: Finalized Bills Count, Today's Net Payable, Total Net Payable, Pending Drafts.
  - **Audit Logging**:
    - `BILL_CREATED`, `DRAFT_UPDATED`, `BILL_FINALIZED`, `BILL_CANCELLED`, `BILL_DELETED` logged under `BILLING_MANAGEMENT`.
- [x] **Phase 9 — Farmer Payments & Ledger Module (शेतकरी देयके व खातेवही)**:
  - **Payment Entry & Disbursement**:
    - Disburse payments via CASH, UPI, or BANK with reference tracking (`farmer-payment-form-dialog.fxml`).
    - Smart allocation across outstanding bills (Auto FIFO or manual selection).
    - Supports full payments, partial payments, and advance payments on credit.
    - Automatic calculation of farmer payable liability and unallocated advance funds.
  - **Farmer Payment Directory (`farmer-payments.fxml`)**:
    - Directory table showing Payment No, Date, Farmer & Village, Amount, Mode, Allocated Amount, Advance Amount, Actions.
    - KPI cards: Total Disbursements, Total Allocated, Unallocated Advance, Payment Count.
  - **Farmer Account Ledger (`farmer-ledger.fxml`)**:
    - Chronological running balance calculation across finalized bills and payment debits.
    - Printable PDF statement export for farmer account reconciliation.
  - **Testing**: 198 unit tests passed with zero failures or errors.

- [x] **Phase 10 — Customer Management Module (ग्राहक व खरेदीदार व्यवस्थापन)**:
  - **Customer Registration & Profile**:
    - Modal dialog (`customer-form-dialog.fxml`) capturing Customer Name (mandatory), Mobile, Business/Firm Name, Address, Village, Optional Credit Limit, and Opening Balance.
    - Automatic collision-free Customer Code generation (`C%04d`).
    - Duplicate detection warning based on matching mobile number or similar customer name.
  - **Opening Balance Accounting Rules**:
    - Non-negative opening balance ($\ge 0$) representing debt owed to dalal at software onboarding.
    - Customer advance is segregated and not recorded as negative opening balance.
    - Opening balance increases customer outstanding but is strictly not counted as a sale invoice.
    - Audit logging via `CUSTOMER_OPENING_BALANCE_SET`.
  - **Credit Limit & Risk Control**:
    - Optional credit limit (null/blank = unlimited credit).
    - Automated risk check (`isSaleAllowedUnderCreditLimit`) verifying if projected outstanding (`Current Outstanding + Proposed Sale`) exceeds limit.
    - Audit logging via `CUSTOMER_CREDIT_LIMIT_CHANGED`.
  - **Customer Directory Screen (`customers.fxml`)**:
    - Complete customer directory table with Customer Code (`C0001`), Name, Mobile, Business, Village, Credit Limit, Outstanding Balance, Customer Advance, Status badge, and Actions (`Profile`, `Edit`, `Activate/Deactivate`).
    - Search across name, mobile, business, village, and ID.
    - Filters: Status (`All`, `Active`, `Inactive`), Balance (`All`, `With Outstanding Balance`, `Settled / Zero Balance`, `With Advance`), and Sort options.
    - 4 Financial KPI summary cards: Total Registered Customers, Active Buyers, Total Receivable (येणे बाकी), and Customer Advance (अनामत).
  - **Customer Profile Screen (`customer-profile.fxml`)**:
    - 5 Financial KPI metric cards: Opening Balance, Total Sales, Total Payments Received, Current Outstanding, Customer Advance.
    - Dual information cards: Customer & Business Details, and Credit Limit Policy & Terms with dynamic badge.
    - Recent Trade Activity timeline table displaying recent sales invoices and payment receipts.
  - **Audit Logging**:
    - Tracked in `audit_logs` under `CUSTOMER_MANAGEMENT` for `CUSTOMER_CREATED`, `CUSTOMER_UPDATED`, `CUSTOMER_OPENING_BALANCE_SET`, `CUSTOMER_CREDIT_LIMIT_CHANGED`, `CUSTOMER_DEACTIVATED`, `CUSTOMER_REACTIVATED`.

- [x] **Phase 11 — Customer Udhari / Credit Sales Module (ग्राहक उधारी व विक्री)**:
  - **Invoice Header & Customer Context**:
    - Collision-safe unique sequence generation (`INV-YYYYMM-0001`) with prefix and month tracking.
    - Sale date (defaults to today), active customer selection, optional due date, and notes.
    - Real-time customer financial context bar: Name, Mobile, Business, Credit Limit, Current Outstanding, and Segregated Customer Advance.
  - **Produce Item Entry & Mandi Math**:
    - Multi-commodity line item entry modal (`customer-sale-form-dialog.fxml`) with Commodity dropdown (active only), Quantity in KG ($> 0$), and Rate per 10 KG ($\ge 0$).
    - Traditional mandi calculation formula: `Line Total = (Quantity in KG / 10) * Rate per 10 KG`.
    - Live real-time calculations using `BigDecimal` with scale 2 (`scale 3` for weight) and `RoundingMode.HALF_UP`.
    - Zero rate confirmation safeguards against accidental mispricing.
  - **Invoice Calculations & Discount Safeguards**:
    - `Gross Total = SUM(Line Totals)`.
    - `Net Total = Gross Total - Discount Amount`.
    - Validations: Discount $\ge 0$, Discount $\le$ Gross Total, Net Total cannot be negative.
  - **Customer Credit Limit Control & Owner Override**:
    - Automated risk calculation: `Projected Outstanding = Current Outstanding + Proposed Sale Net Total`.
    - If `Credit Limit > 0` and `Projected Outstanding > Credit Limit`:
      - Form displays warning banner and blocks direct submission.
      - Requires explicit owner override with mandatory justification reason.
      - Audit trail logged in `audit_logs` with action `CUSTOMER_SALE_CREDIT_OVERRIDE`.
    - Zero interest charged on customer credit accounts.
  - **Draft vs. Finalized Lifecycle**:
    - **Draft Mode**: Save or edit draft sales invoices (`DRAFT`) without impacting customer outstanding balance or ledger.
    - **Finalization**: Atomic JDBC transaction saves sale header, batch inserts line items, updates status to `FINALIZED`, records `finalized_at`, and increases customer outstanding balance.
    - Finalized invoices are permanently locked (read-only).
  - **Cancellation Safety & Balance Protection**:
    - Finalized invoices can be cancelled with a mandatory reason.
    - Blocks cancellation if receipt allocations already exist in `customer_payment_allocations`.
    - Cancelled sales are excluded from customer outstanding liabilities.
    - Audit logged under `CUSTOMER_SALE_CANCELLED`.
  - **Customer Sales Directory Screen (`customer-sales.fxml`)**:
    - Complete sales directory table with Invoice No, Date, Customer & Business, Gross Total, Discount, Net Total, Paid Amount, Outstanding, Status badge, Dynamic Payment Status (`UNPAID`, `PARTIALLY_PAID`, `FULLY_PAID`), and Actions (`View`, `Edit`, `Cancel`, `Delete`).
    - Dynamic search across invoice no, customer name, notes; filters for Status, Customer, and Date ranges.
    - 4 Financial KPI summary cards: Today's Sales, Month's Sales, Total Outstanding, Pending Drafts.
  - **Customer Sale Details Modal (`customer-sale-details-dialog.fxml`)**:
    - Detailed breakdown with invoice summary, customer info, commodity items table, and payment allocation status.
  - **Testing & Packaging**:
    - **264 unit tests pass** with zero failures or errors (`mvn test`).
    - Standalone executable JAR successfully built: `bajimandi-management-system-1.0.0-SNAPSHOT.jar`.

- [x] **Phase 12 — Customer Payment Management & Udhari Ledger Module (ग्राहक जमा पावती व उधारी खातेवही)**:
  - **Internal Mandi Accounting & Zero Customer Receipts Rule**:
    - Strictly internal tracking and accounting software for the mandi dalal.
    - **No customer receipts are printed, generated as PDFs, or issued to buyers**.
    - Retains database table `customer_receipts` purely for dalal's internal financial records.
  - **Internal Customer Payment Entry (`customer-payment-form-dialog.fxml`)**:
    - Auto-generated collision-safe unique payment number (`CPAY-YYYYMM-0001`).
    - Payment date (defaults to today; allows back-dating; rejects distant future dates > 30 days).
    - Customer selection from active buyers with immediate financial context card:
      - Total Finalized Sales (एकूण विक्री)
      - Total Amount Paid (एकूण जमा)
      - Total Outstanding Udhari (येणे बाकी)
      - Unallocated Customer Advance (शिल्लक अनामत)
    - Amount received ($> 0$, formatted in rupees), Mode (`CASH`, `UPI`, `BANK`), Reference Number, Notes.
    - Payments allowed even with zero outstanding invoices (recorded as 100% customer advance).
  - **Manual Invoice Allocation Table**:
    - Lists eligible finalized invoices with pending balance $> 0$, sorted chronologically.
    - Columns: Invoice No, Invoice Date, Invoice Total, Previously Paid, Pending Amount, Amount to Allocate.
    - Quick "Full" (पूर्ण भरा) button shortcut to auto-fill the entire remaining invoice balance.
    - Strict validation rules:
      - No auto-allocation to oldest invoice.
      - No auto-offsetting of advances against invoices.
      - Individual allocation cannot exceed invoice remaining balance.
      - Sum of allocations cannot exceed payment amount.
      - Unallocated remainder is retained as Customer Advance (`Advance = Amount - Total Allocated`).
  - **Transactional Consistency & Concurrency Protection**:
    - `SELECT ... FOR UPDATE` row locking on affected `customer_sales` rows inside an active JDBC transaction.
    - Atomic commit of payment record, batch invoice allocations, and audit logs; automatic rollback on any failure.
  - **Controlled Payment Reversal Workflow**:
    - Controlled reversal modal (`customer-payment-details-dialog.fxml`) with mandatory reason ($\ge 5$ characters), user ID, and timestamp.
    - Preserves historical payment record and sets `status = 'REVERSED'`.
    - Automatically re-establishes unpaid invoice pending balances by excluding reversed allocations from all financial calculations.
    - Audit logged with action `CUSTOMER_PAYMENT_REVERSED`.
  - **Customer Payment History Directory (`customer-payments.fxml`)**:
    - Internal records table showing Payment No, Date, Customer & Business, Amount, Mode, Allocated Amount, Advance Amount, Status badge (`ACTIVE`, `REVERSED`), Reference, and View Details action.
    - Multi-field search, date range pickers, payment mode filter, customer filter, and status filter.
    - 4 Financial KPI summary cards: Total Collections, Active Allocations, Unallocated Advance, Payments Count.
  - **Customer Udhari Ledger (`customer-ledger.fxml`)**:
    - Chronological running balance table following mandi sign conventions:
      - `Customer Outstanding = Opening Balance + Finalized Sales (Debit) - Valid Allocated Payments (Credit)`
      - `Customer Advance = Valid Payments - Total Valid Allocations` (segregated liability).
    - Period Opening Balance calculation incorporating customer account opening balance and prior period sales/allocations.
    - Transaction type filtering (`ALL`, `SALE`, `PAYMENT`) and date range filtering.
    - 6 Financial KPI summary cards: Opening Outstanding, Period Sales, Period Allocated, Payments Inward, Closing Udhari, Available Advance.
  - **Customer Profile & Dashboard Integration**:
    - Customer Profile screen updated with direct navigation to Record Payment, Payment History, Invoices, and Udhari Ledger, plus unpaid and partially paid invoice counts.
    - Financial Dashboard updated with real Today's Collections, Lifetime Outstanding, Lifetime Advances, and Top Outstanding Customers using active receipt allocations.
  - **Testing & Packaging**:
    - **310 unit tests pass** with zero failures, zero errors, and zero regressions (`mvn test`).
    - Standalone executable JAR successfully built: `bajimandi-management-system-1.0.0-SNAPSHOT.jar`.

- [x] **Phase 13 — Reports & PDF Generation Module (अहवाल व पीडीएफ निर्मिती)**:
  - **Farmer Mandi Bill PDF (`FarmerBillPdfService`)**:
    - Authentic Indian mandi auction format (Patti / शेतकरी पट्टी) matching traditional handwritten slips.
    - Header featuring shop branding: *Padmakar Jairamsa Banarase*, APMC yard address, contact details, bill metadata, and farmer details (Name, Village, Phone).
    - Commodity Lot Table: Sr. No., Commodity Name (with local Marathi name), Number of Bags, Net Weight (KG), Auction Rate per 10 KG, and Line Total ($(\text{Net Weight} / 10) \times \text{Rate}$).
    - Mandi Expense Deductions Table: Itemized list of deductions (Hamali, Vehicle Rent/Vahatuk, Mapai, Vehicle Slip/Pavati, Adhat/Commission, Other charges).
    - Net Calculation Box: Gross Produce Total, Less: Deductions, and Net Payable to Farmer in bold Mandi teal.
    - Amount in Words: Converted using Indian accounting format (`NumberToWordsConverter`) into Crores, Lakhs, Thousands, Hundreds, Rupees, and Paise (e.g. *"Thirty-Four Thousand Five Hundred Rupees Only"*).
    - Signatures & Authorization: Farmer signature/acceptance box and Dalal authorized stamp box.
    - Export & Print Integration: Directly accessible from both the Farmer Bills Directory (`handlePrintBill`) and the Farmer Bill Form Dialog.
  - **Farmer Business Reports**:
    - **Farmer Outstanding Report**: Party code, name, phone, village, total finalized bills, total allocated payments, net outstanding payable, and segregated advance balance.
    - **Farmer Account Statement**: Opening payable balance, chronological produce bills, allocated payment debits, running payable, and closing balance.
    - **Farmer Sales / Patti Register**: Bill No, Date, Farmer & Village, Bags, Weight in KG, Gross Total, Deductions, Net Payable.
    - **Farmer Payments Register**: Voucher No, Date, Farmer, Mode (CASH, UPI, BANK), Amount, Allocated to Bills, Unallocated Advance.
  - **Customer Udhari Reports (Strictly Internal Dalal Accounting)**:
    - **CRITICAL RESTRICTION ENFORCED**: Internal management reporting only. No customer-facing receipts are printed, generated, or dispatched to buyers.
    - **Customer Outstanding Report**: Buyer ID, Name, Mobile, Business/Firm, Total Finalized Sales, Total Internal Payments, Net Pending Udhari, Customer Advance.
    - **Customer Account Statement (Internal)**: Opening outstanding balance, credit sale debits, internal payment allocations (credits), running udhari balance.
    - **Invoice-wise Outstanding Report**: Invoice No, Sale Date, Customer, Business, Invoice Total, Amount Paid, Pending Due, and Status (`UNPAID`, `PARTIALLY_PAID`, `PAID`).
    - **Customer Payment Collections Register**: Internal Record No, Date, Customer, Mode, Amount Received, Allocated Amount, Unallocated Advance.
  - **Business Summary Reports (Daily & Monthly)**:
    - Daily Mandi Trading Summary: Date, Farmer Bills Total, Customer Sales Total, Farmer Disbursements Total, Customer Collections Total.
    - Monthly Mandi Trading Summary: Year-Month, Total Produce Inward, Customer Sales Turnover, Farmer Payouts, Customer Inward Collections.
    - **Turnover vs. Profit Disclaimer**: Strictly does not claim gross sales turnover as net profit; clearly presents trade volumes.
  - **Commodity Trade & Arrival Reports**:
    - Summarizes commodity-wise arrivals, bill counts, total bags, total net weight (KG), and auction valuation based on actual finalized transactions.
  - **Robust OpenPDF Architecture & Typography**:
    - Configured with OpenPDF (`com.github.librepdf:openpdf:1.3.40`) with clean modular builders: `PdfFormattingUtil`, `PdfHeaderFooterPageEvent` (two-pass "Page X of Y"), `PdfHeaderBuilder`, `PdfTableBuilder`.
    - Cross-platform Windows TrueType font detection (`arial.ttf` / `mangal.ttf`) for Devanagari/Marathi text and the `₹` symbol, with graceful fallback to Standard Helvetica (`Rs. `) to ensure zero PDF generation crashes.
    - Repeating table headers on multi-page reports, alternating rows, Indian currency grouping (`12,34,567.50`), and page-break-safe layouts.
  - **Reports Screen UI (`reports.fxml` + `ReportController.java`)**:
    - Category pills: Farmer Reports, Customer Udhari, Business Summary, Commodity Trade.
    - Dynamic filter bar: Report selector, date range presets (*This Month, Last Month, Financial Year, Today, Custom Range*), party dropdown, status filter, and real-time search.
    - 4 Dynamic KPI summary metric cards updating based on the selected report.
    - Interactive TableView with non-blocking asynchronous compilation (`Task<Object>`).
    - Action buttons: Generate (तयार करा), Export PDF (पीडीएफ जतन), Print (प्रिंट), and Reset Filters.
  - **Navigation Integration**:
    - Connected in `NavigationManager` for `ViewType.REPORTS` and sidebar navigation button.
  - **Testing & Packaging**:
    - **327 unit tests pass** with zero failures, zero errors, and zero regressions (`mvn test`).
    - Standalone executable JAR successfully built: `bajimandi-management-system-1.0.0-SNAPSHOT.jar`.
