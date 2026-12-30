package com.campus.lostandfound.ui;

import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemCategory;
import com.campus.lostandfound.model.ItemStatus;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for the Data Management &amp; Visualization screen showing live campus statistics.
 */
public class AnalyticsController {

    @FXML
    private Label summaryBannerLabel;
    @FXML
    private PieChart statusPieChart;
    @FXML
    private BarChart<String, Number> categoryBarChart;

    private final AppSession session = AppSession.getInstance();

    @FXML
    public void initialize() {
        session.setOnItemsChanged(this::loadCharts);
        loadCharts();
    }

    private void loadCharts() {
        List<Item> allItems = session.getItems();
        long lost = allItems.stream().filter(i -> i.getStatus() == ItemStatus.LOST).count();
        long found = allItems.stream().filter(i -> i.getStatus() == ItemStatus.FOUND).count();
        long ready = allItems.stream().filter(i -> i.getStatus() == ItemStatus.READY_FOR_PICKUP).count();
        long returned = allItems.stream().filter(i -> i.getStatus() == ItemStatus.RETURNED).count();
        long totalClaims = allItems.stream().mapToLong(i -> i.getClaims().size()).sum();

        summaryBannerLabel.setText(String.format(
                "Total Reports: %d  |  Lost: %d  |  Found: %d  |  Ready for Pickup: %d  |  Returned: %d  |  Total Claims: %d",
                allItems.size(), lost, found, ready, returned, totalClaims
        ));

        ObservableList<PieChart.Data> pieData = FXCollections.observableArrayList(
                new PieChart.Data("Lost (" + lost + ")", lost),
                new PieChart.Data("Found (" + found + ")", found),
                new PieChart.Data("Ready for Pickup (" + ready + ")", ready),
                new PieChart.Data("Returned (" + returned + ")", returned)
        );
        statusPieChart.setData(pieData);

        Map<ItemCategory, Integer> countsByCategory = new EnumMap<>(ItemCategory.class);
        for (ItemCategory cat : ItemCategory.values()) {
            countsByCategory.put(cat, 0);
        }
        for (Item item : allItems) {
            countsByCategory.merge(item.getCategory(), 1, Integer::sum);
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Items");
        for (Map.Entry<ItemCategory, Integer> entry : countsByCategory.entrySet()) {
            series.getData().add(new XYChart.Data<>(entry.getKey().getDisplayName(), entry.getValue()));
        }
        categoryBarChart.getData().setAll(series);
    }

    @FXML
    protected void onBack() {
        session.openDashboard();
    }
}
