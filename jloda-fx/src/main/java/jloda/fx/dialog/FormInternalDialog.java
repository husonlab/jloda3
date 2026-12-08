/*
 * FormInternalDialog.java Copyright (C) 2026 Daniel H. Huson
 *
 *  (Some files contain contributions from other authors, who are then mentioned separately.)
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */

package jloda.fx.dialog;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import jloda.fx.icons.MaterialIcons;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * An internal dialog with several entries that can be embedded in an AnchorPane, in the style of
 * SetParameterInternalDialog.
 * <p>
 * Usage:
 * - Construct with (host, title, message)
 * - add entries with addTextField(), addCheckBox(), addChoiceBox(), or any node with addRow() and add()
 * - set what Apply does with setOnApply(); a validator may refuse the values, its message is then shown and the
 * dialog stays open
 * - show() adds the dialog to the host; Apply, Cancel and Escape remove it again
 * <p>
 * Unlike SetParameterInternalDialog, this dialog does not hide when it loses the focus: a form may open a file
 * chooser or a choice box, both of which take the focus away. It can be dragged by its title. If the form is
 * taller than the host, then the entries scroll.
 * Daniel Huson, 12.2026
 */
public class FormInternalDialog extends Pane {
	private final AnchorPane host;
	private final VBox vBox;
	private final GridPane grid;
	private final Label errorLabel;
	private final Button applyButton;
	private final Button cancelButton;
	private final Map<String, Control> key2control = new LinkedHashMap<>();

	private Runnable onApply = () -> {
	};
	private Runnable onCancel = () -> {
	};
	private Function<Map<String, String>, String> validator = values -> null;
	private int row = 0;
	private double pressX, pressY, startLeft, startTop;

	/**
	 * constructor
	 *
	 * @param host    the pane that the dialog is shown in
	 * @param title   shown in bold at the top, may be null
	 * @param message shown below the title, may be null
	 */
	public FormInternalDialog(AnchorPane host, String title, String message) {
		this.host = Objects.requireNonNull(host, "Host panel must not be null");

		vBox = new VBox(8);
		vBox.setPadding(new Insets(8, 12, 8, 12));
		vBox.setStyle("""
				-fx-background-color: -fx-control-inner-background;
				-fx-border-color: -fx-box-border;
				-fx-border-radius: 8;
				-fx-background-radius: 8;
				-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.20), 12, 0.2, 0, 2);
				""");

		if (title != null) {
			final var titleLabel = new Label(title);
			titleLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
			titleLabel.setMaxWidth(Double.MAX_VALUE);
			titleLabel.setCursor(Cursor.MOVE);
			titleLabel.setOnMousePressed(e -> {
				pressX = e.getSceneX();
				pressY = e.getSceneY();
				startLeft = (AnchorPane.getLeftAnchor(this) != null ? AnchorPane.getLeftAnchor(this) : getLayoutX());
				startTop = (AnchorPane.getTopAnchor(this) != null ? AnchorPane.getTopAnchor(this) : getLayoutY());
				e.consume();
			});
			titleLabel.setOnMouseDragged(e -> {
				AnchorPane.setLeftAnchor(this, Math.max(0, Math.min(startLeft + e.getSceneX() - pressX, host.getWidth() - 40)));
				AnchorPane.setTopAnchor(this, Math.max(0, Math.min(startTop + e.getSceneY() - pressY, host.getHeight() - 30)));
				e.consume();
			});
			vBox.getChildren().add(titleLabel);
		}
		if (message != null) {
			final var messageLabel = new Label(message);
			messageLabel.setWrapText(true);
			vBox.getChildren().add(messageLabel);
		}

		grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(6);
		grid.setPadding(new Insets(2, 6, 2, 0));
		final var labelColumn = new ColumnConstraints();
		final var controlColumn = new ColumnConstraints();
		controlColumn.setHgrow(Priority.ALWAYS);
		grid.getColumnConstraints().addAll(labelColumn, controlColumn);

		final var scrollPane = new ScrollPane(grid);
		scrollPane.setFitToWidth(true);
		scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
		scrollPane.setStyle("-fx-background-color: transparent; -fx-background: -fx-control-inner-background; -fx-padding: 0;");
		// the entries scroll, if the host is not tall enough for all of them
		scrollPane.maxHeightProperty().bind(host.heightProperty().subtract(160));
		vBox.getChildren().add(scrollPane);

		errorLabel = new Label();
		errorLabel.setWrapText(true);
		errorLabel.setStyle("-fx-text-fill: firebrick;");
		errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());
		errorLabel.visibleProperty().bind(errorLabel.textProperty().isNotEmpty());
		vBox.getChildren().add(errorLabel);

		cancelButton = new Button("Cancel");
		MaterialIcons.setIcon(cancelButton, MaterialIcons.cancel);
		applyButton = new Button("Apply");
		MaterialIcons.setIcon(applyButton, MaterialIcons.check);
		final var buttons = new HBox(10, cancelButton, applyButton);
		buttons.setAlignment(Pos.CENTER_RIGHT);
		vBox.getChildren().add(buttons);

		getChildren().add(vBox);

		applyButton.setOnAction(e -> apply());
		cancelButton.setOnAction(e -> {
			hide();
			onCancel.run();
		});
		addEventFilter(KeyEvent.KEY_PRESSED, e -> {
			if (e.getCode() == KeyCode.ESCAPE) {
				e.consume();
				cancelButton.fire();
			} else if (e.getCode() == KeyCode.ENTER && e.getTarget() instanceof TextField && !applyButton.isDisabled()) {
				e.consume();
				apply();
			}
		});
		setOnMousePressed(e -> {
			toFront();
			e.consume();
		});
	}

	/**
	 * add an entry: a label and the node to its right
	 */
	public void addRow(String label, Node node) {
		final var labelNode = new Label(label != null ? label : "");
		grid.addRow(row++, labelNode, node);
		GridPane.setHgrow(node, Priority.ALWAYS);
	}

	/**
	 * add a node that spans the width of the form, a separator or an explanation, say
	 */
	public void add(Node node) {
		grid.add(node, 0, row++, 2, 1);
	}

	public void addSeparator() {
		add(new Separator());
	}

	/**
	 * add a text entry
	 *
	 * @param key the name under which getValues() reports the text
	 */
	public TextField addTextField(String key, String label, String value) {
		final var field = new TextField(value != null ? value : "");
		key2control.put(key, field);
		addRow(label, field);
		return field;
	}

	/**
	 * add a check box. Its value is reported as true or false
	 */
	public CheckBox addCheckBox(String key, String label, boolean value) {
		final var box = new CheckBox();
		box.setSelected(value);
		key2control.put(key, box);
		addRow(label, box);
		return box;
	}

	/**
	 * add a choice
	 */
	public ChoiceBox<String> addChoiceBox(String key, String label, Collection<String> choices, String value) {
		final var choice = new ChoiceBox<String>();
		choice.getItems().addAll(choices);
		choice.setValue(value);
		key2control.put(key, choice);
		addRow(label, choice);
		return choice;
	}

	/**
	 * report the value of a control that was added with addRow() or add() under this name. Text fields, check
	 * boxes and choice boxes are understood
	 */
	public void register(String key, Control control) {
		key2control.put(key, control);
	}

	/**
	 * the control that reports its value under this name, or null
	 */
	public Control getControl(String key) {
		return key2control.get(key);
	}

	/**
	 * the current values of all entries that have a key, in the order in which they were added
	 */
	public Map<String, String> getValues() {
		final var values = new LinkedHashMap<String, String>();
		for (var entry : key2control.entrySet()) {
			final var control = entry.getValue();
			if (control instanceof TextInputControl text)
				values.put(entry.getKey(), text.getText() != null ? text.getText().trim() : "");
			else if (control instanceof CheckBox box)
				values.put(entry.getKey(), String.valueOf(box.isSelected()));
			else if (control instanceof ChoiceBox<?> choice)
				values.put(entry.getKey(), choice.getValue() != null ? choice.getValue().toString() : "");
			else if (control instanceof ComboBox<?> combo)
				values.put(entry.getKey(), combo.getValue() != null ? combo.getValue().toString() : "");
		}
		return values;
	}

	/**
	 * what Apply does, once the validator has accepted the values. The dialog is hidden first
	 */
	public void setOnApply(Runnable onApply) {
		this.onApply = Objects.requireNonNull(onApply);
	}

	public void setOnCancel(Runnable onCancel) {
		this.onCancel = Objects.requireNonNull(onCancel);
	}

	/**
	 * checks the values when Apply is pressed
	 *
	 * @param validator returns null if the values are acceptable, otherwise the message to show
	 */
	public void setValidator(Function<Map<String, String>, String> validator) {
		this.validator = Objects.requireNonNull(validator);
	}

	public void setApplyText(String text) {
		applyButton.setText(text);
	}

	/**
	 * bind this to disable Apply while the form is incomplete
	 */
	public BooleanProperty applyDisableProperty() {
		return applyButton.disableProperty();
	}

	public Button getApplyButton() {
		return applyButton;
	}

	public Button getCancelButton() {
		return cancelButton;
	}

	/**
	 * as pressing Apply: validate, hide and run what was set with setOnApply()
	 *
	 * @return true, if the values were accepted
	 */
	public boolean apply() {
		final var message = validator.apply(getValues());
		if (message != null && !message.isBlank()) {
			errorLabel.setText(message);
			return false;
		}
		errorLabel.setText("");
		hide();
		onApply.run();
		return true;
	}

	/**
	 * adds this dialog to the host. Caller may set AnchorPane anchors on this instance before calling show()
	 */
	public void show() {
		if (!host.getChildren().contains(this))
			host.getChildren().add(this);
		if (AnchorPane.getLeftAnchor(this) == null && AnchorPane.getRightAnchor(this) == null
			&& AnchorPane.getTopAnchor(this) == null && AnchorPane.getBottomAnchor(this) == null) {
			AnchorPane.setLeftAnchor(this, 50.0);
			AnchorPane.setTopAnchor(this, 30.0);
		}
		toFront();
		Platform.runLater(() -> {
			for (var control : key2control.values()) {
				if (control instanceof TextField field) {
					field.requestFocus();
					field.selectAll();
					return;
				}
			}
			applyButton.requestFocus();
		});
	}

	/**
	 * removes this dialog from its host
	 */
	public void hide() {
		host.getChildren().remove(this);
	}

	public boolean isShowing() {
		return host.getChildren().contains(this);
	}
}
