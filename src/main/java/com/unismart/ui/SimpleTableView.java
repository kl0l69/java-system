package com.unismart.ui;

import java.util.List;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** بيعرض بيانات البوابة الشخصية في جدول خفيف بعناوين قابلة لإعادة الاستخدام. */
public final class SimpleTableView {
    /** بنمنع إنشاء نسخة لأن الشاشة بتتعمل بدالة ثابتة. */
    private SimpleTableView() {
    }

    /** بيبني جدول JavaFX من عناوين وصفوف نصية. */
    public static TableView<String[]> create(List<String> headers, List<String[]> rows) {
        TableView<String[]> table = new TableView<>();
        for (int index = 0; index < headers.size(); index++) addColumn(table, headers.get(index), index);
        table.setItems(FXCollections.observableArrayList(rows));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("مفيش بيانات للعرض"));
        return table;
    }

    /** بيضيف عمود بيرجع الخانة المقابلة من كل صف. */
    private static void addColumn(TableView<String[]> table, String title, int index) {
        TableColumn<String[], String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue()[index]));
        table.getColumns().add(column);
    }
}
