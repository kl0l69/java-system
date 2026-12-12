package com.unismart.ui;

import com.unismart.model.AuthenticatedUser;
import com.unismart.model.ModuleDefinition;
import com.unismart.model.ModulePermission;
import com.unismart.model.RecordField;
import com.unismart.model.TableRecord;
import com.unismart.service.PermissionService;
import com.unismart.service.RecordService;
import com.unismart.ui.components.IconButton;
import com.unismart.ui.components.UiIcon;
import com.unismart.util.CsvExporter;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/** شاشة جدول عامة بتقدم البحث وعمليات CRUD والتصدير لكل وحدة. */
public class RecordTableView {
    private final ModuleDefinition module;
    private final AuthenticatedUser user;
    private final RecordService recordService;
    private final PermissionService permissionService;
    private final Window owner;
    private final TableView<TableRecord> table = new TableView<>();
    private final TextField searchField = new TextField();
    private final Label countLabel = new Label();

    /** بيستقبل تعريف الوحدة والمستخدم والخدمات اللي بتحكم الوصول للبيانات. */
    public RecordTableView(ModuleDefinition module, AuthenticatedUser user,
            RecordService recordService, PermissionService permissionService, Window owner) {
        this.module = module;
        this.user = user;
        this.recordService = recordService;
        this.permissionService = permissionService;
        this.owner = owner;
    }

    /** بيرسم الجدول وأزراره حسب صلاحيات الدور الحالي. */
    public Parent create() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(18));
        root.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        root.getStyleClass().add("page-background");
        root.setTop(createToolbar());
        root.setCenter(table);
        createColumns();
        table.setPlaceholder(emptyState());
        refreshRows();
        return root;
    }

    /** بيجهز شريط البحث وعدد السجلات وأزرار الإضافة والتعديل والمسح والتصدير. */
    private VBox createToolbar() {
        searchField.setPromptText("ابحث في " + module.title() + "...");
        searchField.setPrefWidth(210);
        searchField.getStyleClass().add("toolbar-search");
        searchField.setOnAction(event -> refreshRows());
        Button searchButton = IconButton.create("بحث", "search", "secondary-button");
        searchButton.setOnAction(event -> refreshRows());
        Button addButton = actionButton("إضافة", "add", this::addRecord);
        Button editButton = actionButton("تعديل", "edit", this::editRecord);
        Button deleteButton = actionButton("مسح", "delete", this::deleteRecord);
        Button exportButton = IconButton.create("", "export", "icon-button");
        exportButton.setTooltip(new Tooltip("تصدير CSV"));
        exportButton.setOnAction(event -> exportRows());
        Button refreshButton = IconButton.create("", "refresh", "icon-button");
        refreshButton.setTooltip(new Tooltip("تحديث"));
        refreshButton.setOnAction(event -> refreshRows());
        countLabel.getStyleClass().add("count-chip");
        FlowPane bar = new FlowPane(8, 8, countLabel, searchField, searchButton, addButton,
                editButton, deleteButton, exportButton, refreshButton);
        bar.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        bar.getStyleClass().add("table-toolbar");
        VBox toolbar = new VBox(bar);
        toolbar.setPadding(new Insets(0, 0, 12, 0));
        return toolbar;
    }

    /** بيعمل زر عملية وبيخفيه لو الدور الحالي مش مسموحله بيها. */
    private Button actionButton(String label, String action, Runnable callback) {
        String icon = switch (action) {
            case "add" -> "plus";
            case "edit" -> "edit";
            case "delete" -> "trash";
            default -> "settings";
        };
        String styleClass = "delete".equals(action) ? "danger-soft-button" : "secondary-button";
        if ("add".equals(action)) styleClass = "primary-button";
        Button button = IconButton.create(label, icon, styleClass);
        button.setOnAction(event -> callback.run());
        try {
            ModulePermission permission = permissionService.permission(user.roleCode(), module.code());
            boolean allowed = switch (action) {
                case "add" -> permission.canAdd() && !module.readOnly();
                case "edit" -> permission.canEdit() && !module.readOnly();
                case "delete" -> permission.canDelete() && !module.readOnly();
                default -> false;
            };
            button.setVisible(allowed);
            button.setManaged(allowed);
        } catch (SQLException exception) {
            button.setDisable(true);
            showError("مش قادرين نقرأ صلاحيات الوحدة");
        }
        return button;
    }

    /** بيضيف عمود رقم السجل وبعده الأعمدة المعرفة للوحدة. */
    private void createColumns() {
        TableColumn<TableRecord, String> idColumn = new TableColumn<>("رقم");
        idColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(Long.toString(cell.getValue().id())));
        idColumn.setMinWidth(70);
        idColumn.setPrefWidth(70);
        idColumn.setMaxWidth(90);
        table.getColumns().add(idColumn);
        for (RecordField field : module.displayFields()) addColumn(field);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    /** بيضيف عمود ديناميكي مربوط باسم الخانة في تعريف الوحدة. */
    private void addColumn(RecordField field) {
        TableColumn<TableRecord, String> column = new TableColumn<>(field.label());
        String key = field.key();
        column.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().value(key)));
        column.setComparator((left, right) -> compareValues(field.type(), left, right));
        column.setMinWidth(minimumWidthFor(field));
        column.setPrefWidth(minimumWidthFor(field));
        column.setCellFactory(cell -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null || value.isBlank()) {
                    setText(null);
                    setTooltip(null);
                    return;
                }
                setText(value);
                setTooltip(value.length() > 24 ? new Tooltip(value) : null);
            }
        });
        table.getColumns().add(column);
    }

    /** بيحدد أقل عرض للعمود بحيث عنوانه العربي يظهر كامل من غير قطع. */
    private double minimumWidthFor(RecordField field) {
        String label = field.label();
        double text = label == null ? 0 : label.codePointCount(0, label.length()) * 8.6;
        if (isNumericType(field.type())) return Math.max(78, Math.min(150, text + 24));
        return Math.max(96, Math.min(240, text + 34));
    }

    /** بيقارن الأرقام كأرقام والتواريخ النصية بصيغة ISO ترتيبًا زمنيًا. */
    private int compareValues(String type, String first, String second) {
        if (first == null || second == null) {
            if (first == null && second == null) return 0;
            return first == null ? -1 : 1;
        }
        if (!isNumericType(type)) return first.compareToIgnoreCase(second);
        try {
            return new BigDecimal(first).compareTo(new BigDecimal(second));
        } catch (NumberFormatException exception) {
            return first.compareToIgnoreCase(second);
        }
    }

    /** بيتأكد إن نوع الحقل محتاج مقارنة رقمية بدل المقارنة النصية. */
    private boolean isNumericType(String type) {
        return "INTEGER".equals(type) || "DECIMAL".equals(type) || "LEVEL".equals(type)
                || type.startsWith("SCORE_");
    }

    /** بيعرض دعوة واضحة بدل جدول فاضي من غير أي سياق. */
    private VBox emptyState() {
        Label title = new Label("مفيش سجلات للعرض");
        title.getStyleClass().add("empty-state-title");
        Label description = new Label("جرّب تغيّر كلمة البحث أو أضف أول سجل للوحدة.");
        description.getStyleClass().add("muted-text");
        description.setWrapText(true);
        VBox state = new VBox(9, UiIcon.create("book", 34), title, description);
        state.setAlignment(javafx.geometry.Pos.CENTER);
        state.getStyleClass().add("empty-state");
        return state;
    }

    /** بيعيد تحميل الجدول باستخدام نص البحث الحالي. */
    private void refreshRows() {
        try {
            List<TableRecord> rows = recordService.findRecords(module, searchField.getText(), user);
            table.setItems(FXCollections.observableArrayList(rows));
            countLabel.setText(rows.size() + (rows.size() == 1 ? " سجل" : " سجلات"));
        } catch (SQLException | IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    /** بيفتح نموذج إضافة وبعدها يحفظ السجل الجديد. */
    private void addRecord() {
        Map<String, String> values = showEditor(null);
        if (values == null) return;
        boolean saved = saveRecord(0, values);
        if (saved && "users".equals(module.code())) {
            showInfo("اتضاف الحساب. كلمة المرور المبدئية 1234، غيّرها بعد أول دخول.");
        }
    }

    /** بيفتح نموذج تعديل للسجل اللي المستخدم اختاره. */
    private void editRecord() {
        TableRecord selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("اختار سجل الأول");
            return;
        }
        Map<String, String> values = showEditor(selected);
        if (values != null) saveRecord(selected.id(), values);
    }

    /** بيعرض نموذج بسيط لخانات الوحدة ويرجع القيم بعد ضغط حفظ. */
    private Map<String, String> showEditor(TableRecord selected) {
        Dialog<Map<String, String>> dialog = new Dialog<>();
        dialog.setTitle(selected == null ? "إضافة " + module.title() : "تعديل " + module.title());
        dialog.initOwner(owner);
        ButtonType save = new ButtonType("حفظ", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(16));
        Map<String, TextField> inputs = createInputs(form, selected);
        dialog.getDialogPane().setContent(form);
        dialog.setResultConverter(button -> button == save ? collectValues(inputs) : null);
        return dialog.showAndWait().orElse(null);
    }

    /** بيبني حقول النموذج من غير ما يعرض أعمدة محسوبة أو داخلية. */
    private Map<String, TextField> createInputs(GridPane form, TableRecord selected) {
        Map<String, TextField> inputs = new LinkedHashMap<>();
        int index = 0;
        for (RecordField field : module.editableFields()) {
            Label label = new Label(field.label());
            TextField input = new TextField();
            input.setPromptText(field.required() ? "مطلوب" : "اختياري");
            if (selected != null) input.setText(selected.value(field.key()));
            VBox fieldBox = new VBox(5, label, input);
            fieldBox.getStyleClass().add("form-field");
            GridPane.setHgrow(fieldBox, Priority.ALWAYS);
            form.add(fieldBox, index % 2, index / 2);
            inputs.put(field.key(), input);
            index++;
        }
        return inputs;
    }

    /** بيجمع قيم الحقول قبل إرسالها لخدمة السجلات. */
    private Map<String, String> collectValues(Map<String, TextField> inputs) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, TextField> entry : inputs.entrySet()) {
            values.put(entry.getKey(), entry.getValue().getText());
        }
        return values;
    }

    /** بيحفظ البيانات ويحدث الجدول لو العملية نجحت. */
    private boolean saveRecord(long id, Map<String, String> values) {
        try {
            recordService.save(module, id, values, user);
            refreshRows();
            return true;
        } catch (SQLException | IllegalArgumentException exception) {
            showError(messageFor(exception));
            return false;
        }
    }

    /** بيتأكد من المسح وبيحذف الصف المحدد لو المستخدم وافق. */
    private void deleteRecord() {
        TableRecord selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("اختار سجل الأول");
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "متأكد إنك عايز تمسح السجل؟");
        confirm.setTitle("تأكيد المسح");
        confirm.initOwner(owner);
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            recordService.delete(module, selected.id(), user);
            refreshRows();
        } catch (SQLException | IllegalArgumentException exception) {
            showError(messageFor(exception));
        }
    }

    /** بيصدر الصفوف الظاهرة مع عناوينها العربية لملف CSV. */
    private void exportRows() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("حفظ ملف CSV");
        chooser.setInitialFileName(module.code() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        java.io.File file = chooser.showSaveDialog(owner);
        if (file == null) return;
        try {
            CsvExporter.export(file.toPath(), exportHeaders(), exportData());
            showInfo("اتحفظ الملف بنجاح");
        } catch (IOException exception) {
            showError("مش قادرين نحفظ الملف في المكان ده");
        }
    }

    /** بيجهز أسماء الأعمدة اللي هتظهر في ملف التصدير. */
    private List<String> exportHeaders() {
        List<String> headers = new ArrayList<>();
        headers.add("رقم");
        for (RecordField field : module.displayFields()) headers.add(field.label());
        return headers;
    }

    /** بيحول الصفوف الظاهرة لمصفوفات نصية مناسبة لملف CSV. */
    private List<String[]> exportData() {
        List<String[]> rows = new ArrayList<>();
        for (TableRecord record : table.getItems()) {
            String[] row = new String[module.displayFields().size() + 1];
            row[0] = Long.toString(record.id());
            for (int index = 0; index < module.displayFields().size(); index++) {
                row[index + 1] = record.value(module.displayFields().get(index).key());
            }
            rows.add(row);
        }
        return rows;
    }

    /** بيحول أخطاء قاعدة البيانات لرسالة مفهومة بالعربي. */
    private String messageFor(Exception exception) {
        if (exception instanceof IllegalArgumentException) return exception.getMessage();
        String text = exception.getMessage();
        if (text != null && text.toLowerCase().contains("unique")) {
            return "فيه بيانات بنفس الرقم أو الاسم قبل كده";
        }
        if (text != null && text.toLowerCase().contains("foreign key")) {
            return "راجع أرقام الكلية أو القسم أو الطالب المرتبطة بالسجل";
        }
        return "حصلت مشكلة أثناء حفظ البيانات";
    }

    /** بيعرض نافذة خطأ موحدة للشاشات. */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message == null ? "حصلت مشكلة غير متوقعة" : message);
        alert.setTitle("تنبيه");
        alert.initOwner(owner);
        alert.showAndWait();
    }

    /** بيعرض نافذة نجاح أو معلومة للمستخدم. */
    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("UniSmart");
        alert.initOwner(owner);
        alert.showAndWait();
    }
}
