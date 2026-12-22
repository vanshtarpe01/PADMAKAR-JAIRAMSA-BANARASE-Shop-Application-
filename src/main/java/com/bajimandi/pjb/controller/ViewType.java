package com.bajimandi.pjb.controller;

import java.util.List;

/**
 * Enumeration of all primary navigation views in the Bajimandi Dalal Management System.
 * Encapsulates view metadata including titles, descriptions, categories, and planned capabilities.
 */
public enum ViewType {

    DASHBOARD(
            "dashboard",
            "Dashboard",
            "Overview of Mandi operations, payments, and receivables",
            "MAIN",
            "📊",
            "Real-time overview of mandi operations, key financial indicators, and daily business activities.",
            List.of(),
            true
    ),

    FARMERS(
            "farmers",
            "Farmers",
            "Manage farmer profiles, contact info, and villages",
            "FARMER OPERATIONS",
            "👨‍🌾",
            "Central directory for registered produce suppliers and farmers trading in the mandi.",
            List.of(
                    "Search and filter farmers instantly by name, village, or mobile number",
                    "Maintain contact information, residential village, and notes",
                    "Record opening balances and pending ledger statuses",
                    "One-click lookup of historical auction arrivals and produce sales"
            ),
            false
    ),

    FARMER_BILLS(
            "farmer_bills",
            "Farmer Billing",
            "Daily mandi auction bills, item entries & commission deductions",
            "FARMER OPERATIONS",
            "📋",
            "Creation and management of produce arrival bills with commodity line items and expense deductions.",
            List.of(
                    "Multi-commodity bag entry with automatic weight and per-10kg rate calculations",
                    "Configurable Dalal Commission percentage and standard expense deductions",
                    "Complete lifecycle workflow: Draft creation, Finalization, and Cancellation controls",
                    "Professional A4 PDF bill generation with English labels and bilingual commodity names"
            ),
            false
    ),

    PAYMENTS(
            "payments",
            "Farmer Payments",
            "Disburse payments to farmers and manage settlement records",
            "FARMER OPERATIONS",
            "💳",
            "Record cash, bank transfer, and UPI disbursements to farmers against outstanding bills.",
            List.of(
                    "Record payments via Cash, Bank Transfer, or UPI with reference tracking",
                    "Smart allocation across outstanding bills (FIFO or manual allocation)",
                    "Automatic calculation of remaining farmer payable balances",
                    "Printable payment vouchers with farmer signature line"
            ),
            false
    ),

    FARMER_LEDGER(
            "farmer_ledger",
            "Farmer Account Ledger",
            "Complete debit/credit transaction history for farmers",
            "FARMER OPERATIONS",
            "📖",
            "Comprehensive chronological financial statement showing all produce bills, expense deductions, and payments.",
            List.of(
                    "Real-time running balance calculation for each registered farmer",
                    "Date-range and seasonal filtering for periodic account settlement",
                    "Detailed breakdown of every bill credit and payment debit",
                    "Export ledger statement to printable PDF for farmer verification"
            ),
            false
    ),

    CUSTOMERS(
            "customers",
            "Customers",
            "Manage wholesale buyers, retail traders, and credit terms",
            "CUSTOMER MANAGEMENT",
            "👥",
            "Directory of produce buyers, vegetable retailers, and commercial vendors with credit terms.",
            List.of(
                    "Customer contact profiles, business trade names, and delivery locations",
                    "Configurable credit limits with automated risk warnings",
                    "Opening balance management with historical trade ledger tracking",
                    "Quick customer selection during rapid daily sales entry"
            ),
            false
    ),

    CUSTOMER_SALE(
            "customer_sale",
            "Customer Sales",
            "Issue sale invoices to produce buyers & wholesale purchasers",
            "CUSTOMER MANAGEMENT",
            "🛒",
            "Create sales invoices for produce sold to local buyers and traders from daily mandi auctions.",
            List.of(
                    "Fast invoice entry with multiple commodity items, categories, and weights",
                    "Immediate cash settlement or credit recording",
                    "Discount allowances and automatic net total calculations",
                    "Invoice outstanding tracking for payment allocation"
            ),
            false
    ),

    CUSTOMER_PAYMENTS(
            "customer_payments",
            "Customer Payments",
            "Internal records of payments received from produce buyers",
            "CUSTOMER MANAGEMENT",
            "💰",
            "Record and track payments received from buyers against credit sales and advance funds.",
            List.of(
                    "Record customer payments via Cash, Bank Transfer, or UPI with reference tracking",
                    "Manual allocation across eligible finalized sales invoices",
                    "Segregated customer advance balance retention",
                    "Controlled payment reversal workflow preserving original audit history"
            ),
            false
    ),

    CUSTOMER_LEDGER(
            "customer_ledger",
            "Customer Udhari",
            "Track customer credit, outstanding udhari & receipt collections",
            "CUSTOMER MANAGEMENT",
            "📒",
            "Dedicated Udhari tracking module to monitor outstanding credit and record payment receipts from buyers.",
            List.of(
                    "Real-time customer outstanding credit balance and aging overview",
                    "Record customer payment collections via Cash, Bank Transfer, or UPI",
                    "Allocation of payments to unpaid or partially paid sales invoices",
                    "Internal Udhari account statement PDF export"
            ),
            false
    ),

    REPORTS(
            "reports",
            "Reports",
            "Daily trade summaries, commission earnings, and ledger audits",
            "MANAGEMENT & ANALYTICS",
            "📈",
            "Business intelligence and audit reports summarizing mandi trade turnover and outstanding dues.",
            List.of(
                    "Daily Mandi Trading Report: Total produce received vs. produce sold",
                    "Commodity trade volume and sales breakdown",
                    "Expense analysis for Commission, Hamali, Mapai, and Freight",
                    "Outstanding balance reports for farmer payables and customer udhari"
            ),
            false
    ),

    SETTINGS(
            "settings",
            "Settings",
            "Configure shop profile, commission percentages, and backups",
            "SYSTEM CONFIGURATION",
            "⚙️",
            "System configuration for business details, Dalal commission options, expense categories, and backups.",
            List.of(
                    "Shop Profile: Padmakar Jairamsa Banarase, Shop Number, Address, and Contact",
                    "Configurable Dalal Commission percentage presets and defaults",
                    "Expense category configuration and password management",
                    "Offline database backup and one-click restore management"
            ),
            false
    ),

    BACKUP_RESTORE(
            "backup_restore",
            "Database Backup & Restore",
            "Automatic AES-256 encrypted backups, retention & safe restoration",
            "SYSTEM CONFIGURATION",
            "💾",
            "Manage automatic and manual database backups, inspect backup integrity, and perform safe database restore.",
            List.of(
                    "Automatic daily background backups at configured time (default 9:00 PM)",
                    "AES-256-GCM authenticated encryption with unique random IV",
                    "Dual integrity verification with SHA-256 checksum and SQL structural validation",
                    "Grandfather-Father-Son (GFS) retention (7 daily, 4 weekly, 12 monthly)",
                    "Safe restoration with automatic mandatory pre-restore safety backup"
            ),
            false
    ),

    COMMODITIES(
            "commodities",
            "Commodities & Categories",
            "Manage bilingual agricultural commodities and their varieties",
            "MASTER DATA",
            "🌾",
            "Master registry of agricultural commodities and categories with English and Marathi names.",
            List.of(
                    "Define commodity names in English and Marathi with standard units",
                    "Manage categories (varieties) under each commodity",
                    "Case-insensitive duplicate prevention",
                    "Active/Inactive status management preserving historical bills"
            ),
            false
    ),

    EXPENSE_CATEGORIES(
            "expense_categories",
            "Expense Categories",
            "Configure mandi deduction charges (Hamali, Mapai, Freight, etc.)",
            "MASTER DATA",
            "🏷️",
            "Master registry of standard business expense deductions applied on farmer bills.",
            List.of(
                    "Standard categories: Hamali, Vehicle Rent, Mapai, Vehicle Slip, Adhat Charges, Other Expenses",
                    "Custom Marathi names for clear farmer bill printing",
                    "Active/Inactive toggle to control bill deduction availability",
                    "Reference protection ensuring historical bills preserve recorded expense items"
            ),
            false
    );

    private final String id;
    private final String title;
    private final String subtitle;
    private final String category;
    private final String iconGlyph;
    private final String description;
    private final List<String> plannedFeatures;
    private final boolean dashboard;

    ViewType(String id, String title, String subtitle, String category, String iconGlyph,
             String description, List<String> plannedFeatures, boolean dashboard) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.category = category;
        this.iconGlyph = iconGlyph;
        this.description = description;
        this.plannedFeatures = plannedFeatures;
        this.dashboard = dashboard;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public String getCategory() {
        return category;
    }

    public String getIconGlyph() {
        return iconGlyph;
    }

    public String getDescription() {
        return description;
    }

    public List<String> getPlannedFeatures() {
        return plannedFeatures;
    }

    public boolean isDashboard() {
        return dashboard;
    }
}

