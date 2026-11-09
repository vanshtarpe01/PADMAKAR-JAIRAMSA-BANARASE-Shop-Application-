# Bajimandi Management System - Database Architecture
> **Phase 2: Complete Relational Database Design, SQL Scripts & JDBC Integration**

Database Name: `bajimandi_db`  
Target Server: MySQL Community Server 8.x (Local Windows Installation)  
Storage Engine: **InnoDB** (ACID Transactions, Foreign Key Constraints, Row-Level Locking)  
Character Set: `utf8mb4` | Collation: `utf8mb4_unicode_ci`

---

## 1. Script Execution Order

All scripts located in this folder must be executed in the following sequential order:

| Step | Script File | Purpose | Execution Role |
| :--- | :--- | :--- | :--- |
| **1** | `01_create_database.sql` | Creates `bajimandi_db` and non-root `bajimandi_user` | MySQL `root` / Admin |
| **2** | `02_create_tables.sql` | Creates the 16 core tables with primary and foreign keys | `bajimandi_user` or `root` |
| **3** | `03_indexes_and_constraints.sql` | Adds CHECK constraints, uniqueness rules, and indexes | `bajimandi_user` or `root` |
| **4** | `04_initial_master_data.sql` | Seeds admin user, shop profile, expense categories, commodities | `bajimandi_user` or `root` |

---

## 2. MySQL Application User Setup Instructions

To enforce desktop security standards, the application must **never** connect as the MySQL `root` account. Run the following command in **MySQL Workbench** or **MySQL Command Line** as `root`:

```sql
CREATE DATABASE IF NOT EXISTS `bajimandi_db`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'bajimandi_user'@'localhost'
    IDENTIFIED BY 'bajimandi_secure_pass123';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP, CREATE VIEW, SHOW VIEW
    ON `bajimandi_db`.*
    TO 'bajimandi_user'@'localhost';

FLUSH PRIVILEGES;
```

---

## 3. How to Execute Scripts in MySQL Workbench

1. Open **MySQL Workbench** and connect to your local MySQL 8.x instance.
2. Go to **File** -> **Open SQL Script...**
3. Select `01_create_database.sql` and click the ⚡ (**Execute**) icon.
4. Select `02_create_tables.sql` and execute.
5. Select `03_indexes_and_constraints.sql` and execute.
6. Select `04_initial_master_data.sql` and execute.
7. In the left **Navigator** pane, refresh **Schemas**; verify that `bajimandi_db` contains all 16 tables.

---

## 4. Database Relationship & ER Structure

```text
                               +-------------------+
                               |     app_users     |
                               +-------------------+
                                         | 1
                                         | 0..*
                               +-------------------+
                               |    audit_logs     |
                               +-------------------+

    +-------------------+                             +--------------------+
    |      farmers      |                             |     customers      |
    +-------------------+                             +--------------------+
       | 1           | 1                                 | 1            | 1
       | 0..*        | 0..*                              | 0..*         | 0..*
+------------+  +--------------+                  +----------------+  +-------------------+
|   bills    |  |   payments   |                  | customer_sales |  | customer_receipts |
+------------+  +--------------+                  +----------------+  +-------------------+
  | 1      | 1        | 1                           | 1        | 1              | 1
  |        | 0..*     | 0..*                        |          | 0..*           | 0..*
  |        +-----+----+                             |          +-------+--------+
  |              |                                  |                  |
  |              v                                  |                  v
  |    +--------------------+                       |   +------------------------------+
  |    | payment_allocations|                       |   | customer_payment_allocations |
  |    +--------------------+                       |   +------------------------------+
  |                                                 |
  +-------+--------------------+                    +-------+
  | 0..*  | 0..*               |                    | 0..*  |
  v       v                    |                    v       |
+------------+  +--------------+                    +---------------------+
| bill_items |  |bill_expenses |                    | customer_sale_items |
+------------+  +--------------+                    +---------------------+
  | 0..*              | 0..*                          | 0..*
  | 1                 | 1                             | 1
+-------------+ +--------------------+              +-------------+
| commodities | | expense_categories |              | commodities |
+-------------+ +--------------------+              +-------------+
```

---

## 5. Financial Calculation Rules

All currency fields use `DECIMAL(12, 2)` and weights use `DECIMAL(10, 3)`. Float and Double are strictly forbidden.

### Farmer Mandi Bills:
- **Line Item Total:**  
  $$\text{line\_total} = \left(\frac{\text{net\_weight\_kg}}{10}\right) \times \text{rate\_per\_10kg}$$
- **Bill Gross Total:**  
  $$\text{gross\_total} = \sum(\text{bill\_items.line\_total})$$
- **Bill Expense Total:**  
  $$\text{expense\_total} = \sum(\text{bill\_expenses.amount})$$
- **Net Payable to Farmer:**  
  $$\text{net\_payable} = \text{gross\_total} - \text{expense\_total}$$

### Customer Sales:
- **Line Item Total:**  
  $$\text{line\_total} = \left(\frac{\text{quantity\_kg}}{10}\right) \times \text{rate\_per\_10kg}$$
- **Sales Gross Total:**  
  $$\text{gross\_total} = \sum(\text{customer\_sale\_items.line\_total})$$
- **Net Receivable from Customer:**  
  $$\text{net\_total} = \text{gross\_total} - \text{discount\_amount}$$

---

## 6. Ledger Design & Payment Allocation Rules

### Farmer Ledger:
1. **Payable Increase:** Finalized bills increase the amount owed to the farmer.
2. **Payable Decrease:** Payments allocated to finalized bills decrease the amount owed.
3. **Farmer Advance:** Any unallocated payment amount is tracked dynamically as a farmer advance credit:
   $$\text{Farmer Advance} = \text{Total Payments} - \sum(\text{Allocated Amounts})$$
4. **Validation Constraints:**
   - Total allocations for a payment must not exceed the payment amount.
   - Allocations for a bill must not exceed the remaining unpaid balance of the bill.
   - Payment and bill must belong to the exact same farmer (`farmer_id`).

### Customer Ledger:
1. **Receivable Increase:** Opening balance plus finalized customer sales invoices.
2. **Receivable Decrease:** Receipts allocated to sales invoices.
3. **Customer Advance Credit:** Unallocated receipt amounts:
   $$\text{Customer Advance} = \text{Total Receipts} - \sum(\text{Allocated Amounts})$$
4. **Opening Balance Rule:** Recorded once upon onboarding in `customers.opening_balance` with `opening_balance_date`. Advances are never stored as negative opening balances.

---

## 7. Data Integrity & Audit Rules

- **No Cascade Deletion of Financial Records:** Foreign keys on bills, items, expenses, payments, sales, and receipts use `ON DELETE RESTRICT`.
- **Soft Deletion / Status Flags:** Farmers and customers with transaction history cannot be deleted; set `status = 'INACTIVE'`.
- **Finalized Immutability:** Once a bill or sale is `FINALIZED`, line items and amounts cannot be silently edited. Reversals are performed via cancellation records.
- **Audit Logging:** Table `audit_logs` records module, user, old values, and new values via JSON payloads.

