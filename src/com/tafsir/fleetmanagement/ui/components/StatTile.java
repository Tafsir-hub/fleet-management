package com.tafsir.fleetmanagement.ui.components;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

//>> One number tile on the Main Menu: a coloured bar on the left, then a big value, a title and a small comparison line.
//>> The colour comes from the CSS class tile-<accent> (navy, red, green or teal).
public class StatTile extends HBox {

	private final Label value = new Label("\u2014");
	private final Label sub = new Label(" ");
	private String accent;

	public StatTile(String title, String accent) {
		super(14);
		this.accent = accent;
		getStyleClass().addAll("tile", "tile-" + accent);
		setAlignment(Pos.CENTER_LEFT);

		Region bar = new Region();
		bar.getStyleClass().add("tile-accent");
		bar.setMinWidth(5);
		bar.setPrefWidth(5);
		bar.setMaxWidth(5);

		value.getStyleClass().add("tile-value");
		Label titleLabel = new Label(title);
		titleLabel.getStyleClass().add("tile-title");
		sub.getStyleClass().add("tile-sub");

		VBox text = new VBox(2, value, titleLabel, sub);
		text.setAlignment(Pos.CENTER_LEFT);
		getChildren().addAll(bar, text);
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