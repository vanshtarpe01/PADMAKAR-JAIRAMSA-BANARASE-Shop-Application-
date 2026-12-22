package com.bajimandi.pjb.util;

import java.sql.SQLException;

/**
 * Translates low-level technical exceptions into calm, plain-English messages
 * telling the shop owner what happened and what to do next.
 */
public final class ErrorMessageHelper {

    private ErrorMessageHelper() {
    }

    public static String toFriendlyMessage(Throwable ex, String actionDescription) {
        if (ex == null) {
            return "Could not complete " + actionDescription + ". Please try again.";
        }

        Throwable root = unwrap(ex);
        String msg = root.getMessage() != null ? root.getMessage() : "";
        String lower = msg.toLowerCase();

        if (root instanceof SQLException || lower.contains("communications link failure")
                || lower.contains("connection refused") || lower.contains("socket")
                || lower.contains("database connection")) {
            return "Could not connect to the local database during " + actionDescription
                    + ".\nPlease verify that MySQL service is running on this computer and try again.";
        }

        if (lower.contains("duplicate entry") || lower.contains("already exists")) {
            return "A record with the same number or name already exists.\n"
                    + "Please refresh the screen or use a different number/name.";
        }

        if (lower.contains("foreign key") || lower.contains("cannot delete")) {
            return "This record is already linked to existing bills or payments and cannot be removed.\n"
                    + "You may deactivate it instead so past records stay accurate.";
        }

        if (lower.contains("access denied") || lower.contains("permission")) {
            return "Permission was denied while completing " + actionDescription
                    + ".\nPlease check folder permissions or contact your administrator.";
        }

        if (lower.contains("printer") || lower.contains("print")) {
            return "Unable to send document to the printer.\n"
                    + "Please check that your printer is switched on and connected, or use Save PDF instead.";
        }

        // Preserve deliberate business/validation messages cleanly if readable
        if (!msg.isBlank() && !msg.contains("Exception") && !msg.contains("java.") && msg.length() < 260) {
            return msg;
        }

        return "Unable to complete " + actionDescription + ".\nPlease check the entered details and try again.";
    }

    private static Throwable unwrap(Throwable ex) {
        Throwable curr = ex;
        int depth = 0;
        while (curr.getCause() != null && curr.getCause() != curr && depth < 10) {
            if (curr instanceof SQLException) {
                return curr;
            }
            curr = curr.getCause();
            depth++;
        }
        return curr;
    }
}
