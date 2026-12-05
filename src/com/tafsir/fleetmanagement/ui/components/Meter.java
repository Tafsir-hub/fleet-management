package com.tafsir.fleetmanagement.ui.components;

import javafx.geometry.Pos;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

//>> A thin rounded bar: a grey track with a coloured fill. "fraction" is from 0 to 1.
public class Meter extends StackPane {

	public Meter(double fraction, String color) {
		Region track = new Region();
		track.setStyle("-fx-background-color: #E6EAF2; -fx-background-radius: 5;");

		Region fill = new Region();
		fill.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 5;");
		fill.setMinWidth(0);
		fill.maxWidthProperty().bind(widthProperty().multiply(Math.max(0, Math.min(1, fraction))));
		StackPane.setAlignment(fill, Pos.CENTER_LEFT);

		setMinHeight(10);
		setPrefHeight(10);
		setMaxHeight(10);
		getChildren().addAll(track, fill);
	}
}