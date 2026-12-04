package com.tafsir.fleetmanagement.ui.components;

import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

//>> One number tile on the Main Menu: a big value, a title and a small comparison line.
//>> The accent colour comes from the CSS class tile-<accent> (navy, red, green or teal).
public class StatTile extends VBox {

	private final Label value = new Label("\u2014");
	private final Label sub = new Label(" ");
	private String accent;

	public StatTile(String title, String accent) {
		super(2);
		this.accent = accent;
		getStyleClass().addAll("tile", "tile-" + accent);

		value.getStyleClass().add("tile-value");
		Label titleLabel = new Label(title);
		titleLabel.getStyleClass().add("tile-title");
		sub.getStyleClass().add("tile-sub");
		getChildren().addAll(value, titleLabel, sub);
	}

	public void set(String valueText, String subText) {
		value.setText(valueText);
		sub.setText(subText);
	}

	public void setAccent(String newAccent) {
		getStyleClass().remove("tile-" + accent);
		accent = newAccent;
		getStyleClass().add("tile-" + accent);
	}
}