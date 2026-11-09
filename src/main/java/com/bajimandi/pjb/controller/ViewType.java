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
            "Farmers Directory",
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
            "Farmer Billing (Patti)",
            "Daily mandi auction bills, item entries & commission deductions",
            "FARMER OPERATIONS",
            "📋",
            "Creation and management of produce arrival bills (Patti) with commodity line items and expense deductions.",
            List.of(
                    "Multi-commodity bag entry with automatic weight and per-10kg rate calculations",
                    "Standard expense deductions: Hamali, Mapai, Freight, Vehicle Slip, and Commission (Adhat)",
                    "Complete lifecycle workflow: Draft creation, Finalization, and Cancellation controls",
                    "Thermal receipt and A4 PDF bill printing in Marathi and English with shop header"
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
            "Customers & Buyers",
            "Manage wholesale buyers, retail traders, and commission clients",
            "CUSTOMER MANAGEMENT",
            "👥",
            "Directory of produce buyers, vegetable retailers, and commercial vendors with credit terms.",
            List.of(
                    "Customer contact profiles, business trade names, and delivery locations",
                    "Configurable credit limits (Udhari limit) with automated risk warnings",
                    "Opening balance management with historical trade ledger tracking",
                    "Quick customer selection during rapid daily sales entry"
            ),
            false
    ),

    CUSTOMER_SALE(
            "customer_sale",
            "Customer Sales (Vikri)",
            "Issue sale invoices to produce buyers & wholesale purchasers",
            "CUSTOMER MANAGEMENT",
            "🛒",
            "Create sales invoices for produce sold to local buyers and traders from daily mandi auctions.",
            List.of(
                    "Fast invoice entry with multiple commodity items, bag counts, and weights",
                    "Immediate cash settlement or credit (Udhari) recording",
                    "Discount allowances and automatic net total calculations",
                    "Professional sales receipt printing for delivery and transport verification"
            ),
            false
    ),

    CUSTOMER_PAYMENTS(
            "customer_payments",
            "Customer Payments (जमा देयके)",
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
            "Customer Udhari Ledger",
            "Track customer credit, outstanding udhari & receipt collections",
            "CUSTOMER MANAGEMENT",
            "📒",
            "Dedicated Udhari tracking module to monitor outstanding credit and record payment receipts from buyers.",
            List.of(
                    "Real-time customer outstanding credit balance and aging overview",
                    "Record customer payment receipts via Cash, Bank Transfer, or UPI",
                    "Intelligent allocation of payments to overdue sales invoices",
                    "Printable Udhari recovery notices and customer account statements"
            ),
            false
    ),

    REPORTS(
            "reports",
            "Reports & Analytics",
            "Daily trade summaries, commission earnings, and ledger audits",
            "MANAGEMENT & ANALYTICS",
            "📈",
            "Business intelligence and audit reports summarizing mandi commission, trade turnover, and outstanding dues.",
            List.of(
                    "Daily Mandi Trading Report: Total produce received vs. produce sold",
                    "Commission (Adhat) earnings breakdown across commodities and dates",
                    "Expense analysis for Hamali, Mapai, Freight, and Mandi levies",
                    "Outstanding balance aging reports for farmer payables and customer udhari"
            ),
            false
    ),

    SETTINGS(
            "settings",
            "Shop & System Settings",
            "Configure shop profile, bill prefixes, and commodities",
            "SYSTEM CONFIGURATION",
            "⚙️",
            "System configuration for business details, commodities, expense categories, and database maintenance.",
            List.of(
                    "Shop Profile: Padmakar Jairamsa Banarase, Shop Number, Address, and Contact",
                    "Commodity master list with Marathi names and default units of measure",
                    "Customizable expense categories and default deduction rates",
                    "Offline database backup and one-click restore management"
            ),
            false
    ),

    BACKUP_RESTORE(
            "backup_restore",
            "Database Backup & Restore (डेटाबेस बॅकअप आणि पुनर्संचयित)",
            "Automatic AES-256 encrypted backups, GFS retention & safe restoration",
            "SYSTEM CONFIGURATION",
            "💾",
            "Manage automatic and manual database backups, inspect backup integrity, and perform safe database restore.",
            List.of(
                    "Automatic daily background backups at configured time (default 9:00 PM)",
                    "AES-256-GCM authenticated military-grade encryption with unique random IV",
                    "Dual integrity verification with SHA-256 checksum and SQL structural validation",
                    "Grandfather-Father-Son (GFS) retention (7 daily, 4 weekly, 12 monthly)",
                    "Safe restoration with automatic mandatory pre-restore safety backup"
            ),
            false
    ),

    COMMODITIES(
            "commodities",
            "Commodities Master",
            "Manage agricultural produce types, units, and Marathi names",
            "MASTER DATA",
            "🌾",
            "Master registry of agricultural commodities traded in the mandi (Wheat, Soybean, Gram, Onion, etc.).",
            List.of(
                    "Define produce names, Marathi transliterations, and standard units (KG, Bag, Crate)",
                    "Case-insensitive duplicate commodity prevention",
                    "Active/Inactive status management to prevent invalid bill entries",
                    "Safe deactivation with reference integrity protection against accidental deletion"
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

