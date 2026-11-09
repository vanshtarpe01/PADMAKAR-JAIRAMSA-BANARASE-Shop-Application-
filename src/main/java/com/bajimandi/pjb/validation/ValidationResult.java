package com.bajimandi.pjb.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable value object holding validation results.
 * Used across services and controllers to accumulate field validation errors.
 */
public final class ValidationResult {

    private final boolean valid;
    private final List<String> errors;

    private ValidationResult(boolean valid, List<String> errors) {
        this.valid = valid;
        this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
    }

    public static ValidationResult success() {
        return new ValidationResult(true, Collections.emptyList());
    }

    public static ValidationResult failure(String errorMessage) {
        return new ValidationResult(false, List.of(errorMessage));
    }

    public static ValidationResult failure(List<String> errors) {
        return new ValidationResult(false, errors);
    }

    public boolean isValid() {
        return valid;
    }

    public boolean hasErrors() {
        return !valid;
    }

    public List<String> getErrors() {
        return errors;
    }

    public String getFirstError() {
        return errors.isEmpty() ? "" : errors.get(0);
    }

    public String getAllErrorsJoined() {
        return String.join("\n", errors);
    }
}

