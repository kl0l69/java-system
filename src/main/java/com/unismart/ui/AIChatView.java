package com.unismart.ui;

import com.unismart.model.AuthenticatedUser;
import com.unismart.service.AIService;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** نافذة محادثة بتشغل طلبات المساعد في خيط منفصل عن واجهة JavaFX. */
public class AIChatView {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "unismart-ai-worker");
        thread.setDaemon(true);
        return thread;
    });

    private final AuthenticatedUser user;
    private final AIService aiService;
    private final VBox messages = new VBox(12);
    private final TextField questionField = new TextField();
    private final Label status = new Label();
    private final ScrollPane scroll = new ScrollPane(messages);
    private Button sendButton;
    private Button clearButton;
    private FlowPane suggestions;
    private boolean busy;

    /** بيربط نافذة الشات بالمستخدم الحالي وخدمة المساعد. */
    public AIChatView(AuthenticatedUser user, AIService aiService) {
        this.user = user;
        this.aiService = aiService;
    }

    /** بيرسم رأس المساعد وسجل الرسائل والأسئلة المقترحة وخانة الإرسال. */
    public Parent create() {
        BorderPane page = new BorderPane();
        page.setPadding(new Insets(22));
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        page.getStyleClass().add("assistant-page");
        page.setTop(createHeader());

        messages.setPadding(new Insets(18, 8, 24, 8));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("chat-scroll");
        scroll.setPannable(true);
        page.setCenter(scroll);

        page.setBottom(createComposer());
        addWelcomeMessage();
        return page;
    }

    /** بيعرّف بالمساعد وبيوضح حالة الاتصال ومصدر الإجابات. */
    private VBox createHeader() {
        Label title = new Label("المساعد الذكي");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("اسأل عن خدمات الجامعة أو بيانات حسابك المسموح بها.");
        subtitle.getStyleClass().add("muted-text");
        status.setText(aiService.isOnlineConfigured()
                ? "خدمة AI مفعّلة • الإجابة حسب صلاحياتك"
                : "وضع محلي • قاعدة المعرفة والبيانات المسموح بها");
        status.getStyleClass().addAll("assistant-status", "muted-text");

        clearButton = new Button("محادثة جديدة");
        clearButton.getStyleClass().add("secondary-button");
        clearButton.setOnAction(event -> startNewConversation());
        HBox heading = new HBox(12, title, spacer(), clearButton);
        heading.setAlignment(Pos.CENTER_LEFT);
        VBox header = new VBox(6, heading, subtitle, status);
        header.getStyleClass().add("assistant-header");
        header.setPadding(new Insets(0, 0, 12, 0));
        return header;
    }

    /** بيضيف ترحيبًا يوضح للمستخدم حدود المعلومات التي يقدر المساعد يعرضها. */
    private void addWelcomeMessage() {
        addMessage("المساعد الذكي",
                "أهلاً " + user.displayName() + " 👋\n"
                        + "اسألني عن خدمات UniSmart. هعتمد على قاعدة المعرفة وبيانات حسابك المسموح بها، "
                        + "ولو المعلومة مش متاحة هقولك بوضوح.",
                "assistant");
    }

    /** بيجهز أزرار الأسئلة المقترحة وحقل إرسال الرسالة. */
    private VBox createComposer() {
        suggestions = new FlowPane(8, 8);
        suggestions.getStyleClass().add("chat-suggestions");
        addRoleSuggestions();

        questionField.setPromptText("اكتب سؤالك هنا…");
        questionField.setAlignment(Pos.CENTER_RIGHT);
        questionField.getStyleClass().add("chat-input");
        questionField.setOnAction(event -> sendQuestion());
        HBox.setHgrow(questionField, Priority.ALWAYS);

        sendButton = new Button("إرسال");
        sendButton.getStyleClass().add("primary-button");
        sendButton.setDefaultButton(true);
        sendButton.setOnAction(event -> sendQuestion());
        HBox input = new HBox(10, questionField, sendButton);
        input.setAlignment(Pos.CENTER);
        VBox composer = new VBox(10, suggestions, input);
        composer.getStyleClass().add("chat-composer");
        composer.setPadding(new Insets(12, 0, 0, 0));
        return composer;
    }

    /** بيختار أسئلة جاهزة حسب دور المستخدم من غير اقتراح بيانات مش مسموح بها. */
    private void addRoleSuggestions() {
        if ("STUDENT".equals(user.roleCode())) {
            addSuggestion("إزاي أطلع النتيجة؟");
            addSuggestion("إزاي أقدم طلب؟");
        } else if ("EMPLOYEE".equals(user.roleCode())) {
            addSuggestion("إزاي أسجل الحضور؟");
            addSuggestion("إيه إجازاتي المسجلة؟");
        } else {
            addSuggestion("إزاي أقدم طلب؟");
            addSuggestion("إزاي أسجل الحضور؟");
        }
    }

    /** بيضيف سؤال جاهز يملأ خانة الإدخال ويرسله. */
    private void addSuggestion(String question) {
        Button button = new Button(question);
        button.getStyleClass().add("suggestion-button");
        button.setOnAction(event -> {
            questionField.setText(question);
            sendQuestion();
        });
        suggestions.getChildren().add(button);
    }

    /** بيضيف فقاعة برسالة المستخدم أو المساعد مع اسم المرسل ووقت الإرسال. */
    private void addMessage(String sender, String text, String kind) {
        Label content = new Label(text);
        content.setWrapText(true);
        content.setMaxWidth(620);
        content.getStyleClass().add("chat-message-content");

        Label author = new Label(sender);
        author.getStyleClass().add("chat-message-author");
        Label time = new Label(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        time.getStyleClass().add("chat-message-time");
        HBox metadata = new HBox(8, author, time);
        metadata.setAlignment(Pos.CENTER_RIGHT);

        VBox bubble = new VBox(6, metadata, content);
        bubble.getStyleClass().addAll("chat-bubble", "assistant".equals(kind)
                ? "chat-assistant" : "chat-user");
        bubble.setMaxWidth(660);
        HBox row = new HBox(bubble);
        row.setMaxWidth(Double.MAX_VALUE);
        row.setAlignment("assistant".equals(kind) ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
        messages.getChildren().add(row);
        Platform.runLater(() -> scroll.setVvalue(1));
    }

    /** بيمنع الطلبات الفارغة أو المتزامنة ويعرض مؤشر انتظار لحد وصول الإجابة. */
    private void sendQuestion() {
        if (busy) return;
        String question = questionField.getText().trim();
        if (question.isEmpty()) {
            status.setText("اكتب سؤالك الأول.");
            return;
        }
        questionField.clear();
        addMessage("أنت", question, "user");
        addPendingMessage();
        busy = true;
        setControlsDisabled(true);
        status.setText("جاري تجهيز الرد…");
        WORKER.execute(() -> askInBackground(question));
    }

    /** بينفذ السؤال بعيد عن JavaFX وبعدين يرجع الرد للخيط الرسومي. */
    private void askInBackground(String question) {
        String answer;
        try {
            answer = aiService.ask(user, question);
        } catch (RuntimeException exception) {
            answer = exception.getMessage() == null ? "تعذر تجهيز الرد." : exception.getMessage();
        }
        String finalAnswer = answer;
        Platform.runLater(() -> showAnswer(finalAnswer));
    }

    /** بيشيل مؤشر الانتظار ويعرض الإجابة النهائية ويرجع عناصر الإرسال لحالتها. */
    private void showAnswer(String answer) {
        messages.getChildren().removeIf(node ->
                node instanceof HBox row && row.getChildren().stream().anyMatch(child ->
                        child instanceof VBox bubble && bubble.getStyleClass().contains("chat-pending")));
        addMessage("UniSmart", answer, "assistant");
        busy = false;
        setControlsDisabled(false);
        status.setText(aiService.isOnlineConfigured()
                ? "خدمة AI مفعّلة • الإجابة حسب صلاحياتك"
                : "وضع محلي • قاعدة المعرفة والبيانات المسموح بها");
    }

    /** بيضيف رسالة انتظار منفصلة عشان تتشال عند وصول الرد. */
    private void addPendingMessage() {
        Label label = new Label("براجع المعلومات المتاحة وبجهز الرد…");
        label.setWrapText(true);
        label.setMaxWidth(620);
        label.getStyleClass().add("chat-message-content");
        VBox bubble = new VBox(label);
        bubble.getStyleClass().addAll("chat-bubble", "chat-assistant", "chat-pending");
        HBox row = new HBox(bubble);
        row.setMaxWidth(Double.MAX_VALUE);
        row.setAlignment(Pos.CENTER_LEFT);
        messages.getChildren().add(row);
        Platform.runLater(() -> scroll.setVvalue(1));
    }

    /** بيفرغ المحادثة المعروضة وبيبدأ برسالة ترحيب من جديد. */
    private void startNewConversation() {
        if (busy) return;
        messages.getChildren().clear();
        addWelcomeMessage();
        status.setText(aiService.isOnlineConfigured()
                ? "محادثة جديدة • خدمة AI مفعّلة"
                : "محادثة جديدة • وضع محلي");
    }

    /** بيوقف الكتابة مؤقتًا لمنع إرسال طلبات متداخلة. */
    private void setControlsDisabled(boolean disabled) {
        questionField.setDisable(disabled);
        sendButton.setDisable(disabled);
        clearButton.setDisable(disabled);
        suggestions.setDisable(disabled);
    }

    /** بيرجع مساحة مرنة تفصل العنوان عن زر المحادثة الجديدة. */
    private Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }
}
