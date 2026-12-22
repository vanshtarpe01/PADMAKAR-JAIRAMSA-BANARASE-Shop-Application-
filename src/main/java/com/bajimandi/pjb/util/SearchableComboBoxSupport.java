package com.bajimandi.pjb.util;

import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.input.KeyCode;
import javafx.util.StringConverter;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Utility that adds clean, reliable type-to-search filtering to JavaFX ComboBoxes
 * for Farmers, Customers, and Commodities without breaking value binding.
 */
public final class SearchableComboBoxSupport {

    private static final String FILTERING_PROP = "pjb.searchable.filtering";

    private SearchableComboBoxSupport() {
        // Utility class
    }

    /**
     * Returns true while SearchableComboBoxSupport is updating the predicate or restoring selection internally.
     */
    public static boolean isInternalUpdate(ComboBox<?> comboBox) {
        return comboBox != null && Boolean.TRUE.equals(comboBox.getProperties().get(FILTERING_PROP));
    }

    /**
     * Installs type-to-search filtering on the given ComboBox backed by {@code sourceItems}.
     *
     * @param comboBox      The ComboBox to make searchable.
     * @param sourceItems   The backing ObservableList populated from database/service.
     * @param displayMapper Function mapping an item to its display text.
     * @param searchMapper  Function mapping an item to searchable text (e.g. name + village + mobile).
     * @param <T>           Item type.
     */
    public static <T> void install(ComboBox<T> comboBox,
                                   ObservableList<T> sourceItems,
                                   Function<T, String> displayMapper,
                                   Function<T, String> searchMapper) {
        if (comboBox == null || sourceItems == null || displayMapper == null) {
            return;
        }

        Function<T, String> effectiveSearchMapper = (searchMapper != null) ? searchMapper : displayMapper;

        comboBox.setEditable(true);
        comboBox.setVisibleRowCount(8);

        FilteredList<T> filteredItems = new FilteredList<>(sourceItems, item -> true);
        comboBox.setItems(filteredItems);

        final boolean[] isUpdatingText = {false};

        comboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : Objects.toString(displayMapper.apply(item), "");
            }

            @Override
            public T fromString(String string) {
                if (string == null || string.isBlank()) {
                    return null;
                }
                String trimmed = string.trim();
                for (T item : sourceItems) {
                    String disp = displayMapper.apply(item);
                    if (disp != null && disp.equalsIgnoreCase(trimmed)) {
                        return item;
                    }
                }
                // Preserve current selection while typing or when committing partial single-match input
                T current = comboBox.getValue();
                if (current != null && comboBox.getEditor().isFocused()) {
                    return current;
                }
                if (filteredItems.size() == 1) {
                    return filteredItems.get(0);
                }
                if (current != null) {
                    return current;
                }
                return null;
            }
        });

        comboBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText((empty || item == null) ? null : displayMapper.apply(item));
            }
        });

        // Keep editor text synchronized when value changes programmatically or via mouse click
        comboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (isInternalUpdate(comboBox)) {
                return;
            }
            isUpdatingText[0] = true;
            try {
                if (newVal == null) {
                    if (!comboBox.getEditor().isFocused()) {
                        comboBox.getEditor().clear();
                    }
                } else {
                    String text = displayMapper.apply(newVal);
                    if (!Objects.equals(comboBox.getEditor().getText(), text)) {
                        comboBox.getEditor().setText(text);
                    }
                }
            } finally {
                isUpdatingText[0] = false;
            }
        });

        // Filter items ONLY while user is actively typing in the editor
        comboBox.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            if (isUpdatingText[0] || !comboBox.getEditor().isFocused()) {
                return;
            }

            T selected = comboBox.getValue();
            if (selected != null && Objects.equals(displayMapper.apply(selected), newText)) {
                updatePredicatePreservingSelection(comboBox, filteredItems, displayMapper, isUpdatingText, item -> true, false);
                return;
            }

            final String filter = (newText == null) ? "" : newText.trim().toLowerCase();
            Predicate<T> pred = item -> {
                if (filter.isEmpty()) {
                    return true;
                }
                String searchable = effectiveSearchMapper.apply(item);
                return searchable != null && searchable.toLowerCase().contains(filter);
            };
            updatePredicatePreservingSelection(comboBox, filteredItems, displayMapper, isUpdatingText, pred, false);

            if (!filter.isEmpty() && !comboBox.isShowing() && !filteredItems.isEmpty()) {
                comboBox.show();
            }
        });

        // When user opens the popup while editor already shows the full selected item (or empty), show all choices
        comboBox.showingProperty().addListener((obs, wasShowing, isNowShowing) -> {
            if (isNowShowing) {
                T selected = comboBox.getValue();
                String editorText = comboBox.getEditor().getText();
                boolean showingSelectedText = selected != null && Objects.equals(displayMapper.apply(selected), editorText);
                if (editorText == null || editorText.isBlank() || showingSelectedText) {
                    updatePredicatePreservingSelection(comboBox, filteredItems, displayMapper, isUpdatingText, item -> true, true);
                }
            }
        });

        // On Enter inside the popup, commit single match cleanly
        comboBox.getEditor().setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER && comboBox.isShowing() && filteredItems.size() == 1) {
                comboBox.setValue(filteredItems.get(0));
                comboBox.hide();
            }
        });

        comboBox.getEditor().focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
            if (!isNowFocused) {
                String editorText = comboBox.getEditor().getText();
                T val = comboBox.getValue();
                String valDisp = (val != null) ? displayMapper.apply(val) : null;

                // Already cleanly selected and synced — do not mutate items or re-trigger listeners on blur!
                if (val != null && Objects.equals(valDisp, editorText)) {
                    return;
                }

                isUpdatingText[0] = true;
                try {
                    if (editorText == null || editorText.isBlank()) {
                        comboBox.setValue(null);
                        comboBox.getEditor().clear();
                    } else if (filteredItems.size() == 1) {
                        T single = filteredItems.get(0);
                        comboBox.setValue(single);
                        comboBox.getEditor().setText(displayMapper.apply(single));
                    } else if (val != null) {
                        comboBox.getEditor().setText(valDisp);
                    } else {
                        comboBox.getEditor().clear();
                    }
                } finally {
                    isUpdatingText[0] = false;
                }
            }
        });

        sourceItems.addListener((ListChangeListener<T>) c -> {
            T val = comboBox.getValue();
            if (val != null) {
                isUpdatingText[0] = true;
                try {
                    comboBox.getEditor().setText(displayMapper.apply(val));
                } finally {
                    isUpdatingText[0] = false;
                }
            }
        });
    }

    private static <T> void updatePredicatePreservingSelection(ComboBox<T> comboBox,
                                                                   FilteredList<T> filteredItems,
                                                                   Function<T, String> displayMapper,
                                                                   boolean[] isUpdatingText,
                                                                   Predicate<T> predicate,
                                                                   boolean restoreValue) {
        T preserved = comboBox.getValue();
        comboBox.getProperties().put(FILTERING_PROP, Boolean.TRUE);
        isUpdatingText[0] = true;
        try {
            filteredItems.setPredicate(predicate);
            if (restoreValue && preserved != null) {
                comboBox.setValue(preserved);
                comboBox.getSelectionModel().select(preserved);
                String disp = displayMapper.apply(preserved);
                if (disp != null && !Objects.equals(comboBox.getEditor().getText(), disp)) {
                    comboBox.getEditor().setText(disp);
                }
            }
        } finally {
            isUpdatingText[0] = false;
            comboBox.getProperties().remove(FILTERING_PROP);
        }
    }

    /**
     * Convenience overload creating an empty ObservableList and attaching searchable filtering.
     */
    public static <T> ObservableList<T> installNewBackingList(ComboBox<T> comboBox,
                                                              Function<T, String> displayMapper,
                                                              Function<T, String> searchMapper) {
        ObservableList<T> backing = FXCollections.observableArrayList();
        install(comboBox, backing, displayMapper, searchMapper);
        return backing;
    }
}
