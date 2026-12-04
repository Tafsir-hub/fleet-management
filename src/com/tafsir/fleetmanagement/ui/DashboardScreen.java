package com.tafsir.fleetmanagement.ui;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import com.tafsir.fleetmanagement.ui.components.PrimaryButton;

import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

//>> The Dashboard screen: explains the four Tableau dashboards and opens the live workbook in Tableau Desktop.
//>> The workbook reads the fleet_management database directly, so it always shows the current data.
public class DashboardScreen extends VBox {

	// The workbook sits in the project folder, which is the working folder when the app runs from Eclipse
	private static final String WORKBOOK = "FMAS_Dashboard.twb";

	private final HostServices host;
	private final MessageBar messageBar = new MessageBar();

	public DashboardScreen(HostServices host) {
		this.host = host;
		setSpacing(12);
		setPadding(new Insets(24));

		Label title = new Label("FLEET DASHBOARDS");
		title.getStyleClass().add("section-title");

		Label intro = new Label("Four Tableau dashboards built on the live fleet database. "
				+ "Open them in Tableau Desktop to filter by time window, top N and vehicle.");
		intro.getStyleClass().add("muted");
		intro.setWrapText(true);

		PrimaryButton open = new PrimaryButton("Open live dashboard in Tableau");
		open.setOnAction(e -> openWorkbook());

		Label list = new Label(
				"Fleet Pulse: KPIs, spend, MPG and the weekly rhythm\n"
				+ "Leaderboard: driver podium, vehicle medals, top fuel and maintenance\n"
				+ "Cost Control: cost against usage, cost per mile, maintenance mix\n"
				+ "Anomaly Watch: weekly MPG heatmap and the alert list");
		list.setLineSpacing(6);

		Label note = new Label("Tableau Desktop must be installed. If it asks you to sign in to MySQL, "
				+ "use the same database login as FMAS. To see new data, close Tableau and open the dashboard again, or press F7 to leave presentation mode and F5 to refresh.");
		note.getStyleClass().add("muted");
		note.setWrapText(true);

		getChildren().addAll(title, intro, open, messageBar, list, note);
	}

	// PowerShell: find a Tableau window that already shows the workbook, restore it only if minimized, then bring it to the front
	private static final String FIND_OPEN_WINDOW =
			"Add-Type -Name W -Namespace N -MemberDefinition '[DllImport(\"user32.dll\")] public static extern bool ShowWindowAsync(IntPtr h, int c); "
			+ "[DllImport(\"user32.dll\")] public static extern bool IsIconic(IntPtr h);'; "
			+ "$p = Get-Process tableau -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like '*FMAS_Dashboard*' } | Select-Object -First 1; "
			+ "if ($p) { if ([N.W]::IsIconic($p.MainWindowHandle)) { [N.W]::ShowWindowAsync($p.MainWindowHandle, 9) | Out-Null }; "
			+ "(New-Object -ComObject WScript.Shell).AppActivate($p.Id) | Out-Null; 'FOUND' } else { 'NONE' }";

	private void openWorkbook() {
		File file = new File(WORKBOOK);
		if (!file.exists()) {
			messageBar.error("Could not find " + WORKBOOK + " in the project folder");
			return;
		}
		messageBar.success("Opening the dashboard in Tableau. This can take a few seconds.");
		// The check takes a moment, so it runs in the background and never freezes the screen
		Thread worker = new Thread(() -> {
			boolean alreadyOpen = isAlreadyOpen();
			Platform.runLater(() -> {
				if (alreadyOpen) {
					messageBar.success("The dashboard is already open in Tableau. Switched to it.");
					return;
				}
				try {
					host.showDocument(file.toURI().toString());
				} catch (Exception e) {
					e.printStackTrace();
					messageBar.error("Could not open the dashboard. Open " + WORKBOOK + " in Tableau Desktop.");
				}
			});
		});
		worker.setDaemon(true);
		worker.start();
	}

	// PowerShell reads the script safely when it is passed as Base64 text, so quotes inside it cause no trouble
	private static String encode(String script) {
		return Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
	}

	// True when a Tableau window with this workbook is already open (it is then brought to the front)
	private boolean isAlreadyOpen() {
		try {
			Process p = new ProcessBuilder("powershell", "-NoProfile", "-EncodedCommand", encode(FIND_OPEN_WINDOW))
					.redirectErrorStream(true).start();
			try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
				String line;
				while ((line = r.readLine()) != null) {
					if (line.trim().equals("FOUND")) {
						return true;
					}
				}
			}
		} catch (Exception e) {
			// If the check fails for any reason, fall back to opening the workbook normally
		}
		return false;
	}
}