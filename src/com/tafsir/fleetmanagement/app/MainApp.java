package com.tafsir.fleetmanagement.app;

import com.tafsir.fleetmanagement.ui.DashboardScreen;
import com.tafsir.fleetmanagement.ui.FuelScreen;
import com.tafsir.fleetmanagement.ui.LoginScreen;
import com.tafsir.fleetmanagement.ui.MainMenuScreen;
import com.tafsir.fleetmanagement.ui.ReportsScreen;
import com.tafsir.fleetmanagement.ui.TripScreen;
import com.tafsir.fleetmanagement.ui.VehicleScreen;
import com.tafsir.fleetmanagement.ui.components.AppShell;
import com.tafsir.fleetmanagement.ui.components.Dialogs;

import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    private Scene scene;
    private AppShell shell;

    @Override
    public void start(Stage stage) {
        scene = new Scene(new LoginScreen(this::showMainMenu), 1100, 650);   //>> after a good login the Main Menu opens (TC-27)
        scene.getStylesheets().add(getClass().getResource("/fmas.css").toExternalForm());
        stage.setTitle("FMAS - Fleet Management & Analytics System");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
        
    }

    private void showMainMenu() {
        show("FMAS \u2014 Main Menu", "Main Menu", new MainMenuScreen(this::quickAction));   //>> "Main Menu" highlighted in the sidebar
    }

    private VehicleScreen showVehicles() {
        VehicleScreen screen = new VehicleScreen(this::syncSidebar);
        show("FMAS \u2014 Vehicle Management", "Vehicles", screen);
        return screen;
    }
    
    private void showDrivers() {
    	VehicleScreen screen = new VehicleScreen(this::syncSidebar);
    	screen.showDriversTab();
    	show("FMAS \u2014 Vehicle Management", "Drivers", screen);
    }
    
    private TripScreen showTrips() {
        TripScreen screen = new TripScreen();
        show("FMAS — Trip Logging", "Trips", screen);
        return screen;
    }
    
    private FuelScreen showFuel() {
        FuelScreen screen = new FuelScreen(this::syncSidebar);
        show("FMAS — Fuel & Maintenance", "Fuel", screen);
        return screen;
    }
    
    private FuelScreen showMaintenance() {
        FuelScreen screen = new FuelScreen(this::syncSidebar);
        screen.showMaintenanceTab();
        show("FMAS \u2014 Fuel & Maintenance", "Maintenance", screen);
        return screen;
    }
    
    private void showReports() {
        show("FMAS \u2014 Reports", "Reports", new ReportsScreen());
    }
    
    private void showDashboard() {
        show("FMAS \u2014 Dashboard", "Dashboard", new DashboardScreen(getHostServices()));
    }
    

    //>> The one place that builds a framed screen: header, sidebar and content.
    private void show(String title, String selectedNav, Node content) {
        shell = new AppShell(title, selectedNav, content, this::navigate);
        scene.setRoot(shell);
    }

    //>> Called by a screen when its tab changes (Drivers/Vehicles, Maintenance/Fuel): moves the sidebar highlight only
    private void syncSidebar(String name) {
        if (shell != null) shell.selectNav(name);
    }

    //>> Called by the sidebar with the name of the clicked item.
    private void navigate(String name) {
        switch (name) {
            case "Main Menu":
                showMainMenu();
                break;
            case "Vehicles":
                showVehicles();
                break;
            case "Drivers":
            	showDrivers();
            	break;
            case "Logout":
                scene.setRoot(new LoginScreen(this::showMainMenu));   //>> a NEW login screen: empty fields (TC-29)
                break;
            case "Trips":
            	showTrips();
            	break;
            case "Fuel":
                showFuel();
                break;
            case "Maintenance":
            	showMaintenance();
            	break;
            case "Reports":
            	showReports();
            	break;
            case "Dashboard":
            	showDashboard();
            	break;
            default:
                Dialogs.info("Coming later", name + " is built in a later slice.");
        }
    }

    private void quickAction(String action) {
        switch (action) {
            case "Add Vehicle":
                showVehicles().openAddForm();   //>> opens the Vehicles screen and the Add Vehicle dialog
                break;
            case "Log Trip":
                showTrips().focusForm();        //>> the form is on the screen: cursor goes to Vehicle
                break;
            case "Record Fuel":
                showFuel().focusForm();
                break;
            case "Maintenance":
                showMaintenance().focusForm();
                break;
            default:
                Dialogs.info("Coming later", action + " is built in a later slice.");
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}