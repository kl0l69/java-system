package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** بيختبر إجابات قاعدة المعرفة وحدود البيانات الشخصية في طلب المساعد. */
class AIServiceTest {
    @TempDir
    Path tempDirectory;

    private Database database;
    private AuthenticatedUser student;

    /** بيجهز قاعدة بيانات مؤقتة وحساب طالب لاختبارات المساعد. */
    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDirectory.resolve("assistant.db"));
        database.initialize();
        student = new AuthenticationService(database)
                .authenticate("student01", "1234", "STUDENT").user();
    }

    /** بيفضل إجابة قاعدة المعرفة المطابقة على إجابة تشترك في كلمة عامة واحدة. */
    @Test
    void prefersTheMostRelevantKnowledgeAnswerWhenOffline() throws Exception {
        addKnowledgeEntry("التظلمات", "كيف أقدم تظلما؟",
                "قدم طلب تظلم من بوابة الطالب خلال المدة المعلنة.",
                "تظلم تظلمات اقدم نتيجة");

        AIService service = offlineService();
        String answer = service.ask(student, "إزاي أقدم تظلم على النتيجة؟");

        assertTrue(answer.contains("خلال المدة المعلنة"));
        assertTrue(answer.contains("طلب تظلم"));
    }

    /** بيبني سياق الطلب من درجات وطلبات الطالب المسجل دخوله فقط. */
    @Test
    void onlineRequestContainsOnlyTheCurrentStudentsPersonalRecords() throws Exception {
        addStudentRequest(1, "CURRENT_STUDENT_REQUEST");
        addStudentRequest(2, "OTHER_STUDENT_PRIVATE_MARKER");

        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"choices\":[{\"message\":{\"content\":\"رد تجريبي\"}}]}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/chat";
            AIService service = new AIService(database, new PortalService(database),
                    new AIService.AISettings("test-key", endpoint, "test-model", "openai"));

            assertEquals("رد تجريبي", service.ask(student, "إزاي أقدم طلب؟"));
        } finally {
            server.stop(0);
        }

        String body = requestBody.get();
        String systemMessage = JsonParser.parseString(body).getAsJsonObject()
                .getAsJsonArray("messages").get(0).getAsJsonObject()
                .get("content").getAsString();
        assertTrue(systemMessage.contains("CURRENT_STUDENT_REQUEST"));
        assertFalse(systemMessage.contains("OTHER_STUDENT_PRIVATE_MARKER"));
        assertTrue(systemMessage.contains("إزاي أقدم طلب؟"));
    }

    /** بيستخدم ترويسة Gemini ويضع السياق الشخصي في تعليمات النظام فقط. */
    @Test
    void sendsScopedContextThroughTheGeminiApiFormat() throws Exception {
        addStudentRequest(1, "CURRENT_STUDENT_REQUEST");
        addStudentRequest(2, "OTHER_STUDENT_PRIVATE_MARKER");

        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> apiKeyHeader = new AtomicReference<>();
        AtomicReference<String> requestPath = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1beta/models/gemini-2.5-flash:generateContent", exchange -> {
            requestPath.set(exchange.getRequestURI().toString());
            apiKeyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"رد Gemini\"}]}}]}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort()
                    + "/v1beta/models/{model}:generateContent";
            AIService service = new AIService(database, new PortalService(database),
                    new AIService.AISettings("test-key", endpoint, "gemini-2.5-flash", "gemini"));

            assertEquals("رد Gemini", service.ask(student, "إزاي أقدم طلب؟"));
        } finally {
            server.stop(0);
        }

        String body = requestBody.get();
        String systemInstruction = JsonParser.parseString(body).getAsJsonObject()
                .getAsJsonObject("systemInstruction").getAsJsonArray("parts")
                .get(0).getAsJsonObject().get("text").getAsString();
        assertEquals("test-key", apiKeyHeader.get());
        assertTrue(requestPath.get().endsWith("gemini-2.5-flash:generateContent"));
        assertFalse(requestPath.get().contains("key="));
        assertTrue(systemInstruction.contains("CURRENT_STUDENT_REQUEST"));
        assertFalse(systemInstruction.contains("OTHER_STUDENT_PRIVATE_MARKER"));
    }

    /** بيرفض الأسئلة المفرطة في الطول قبل إرسالها أو تخزينها. */
    @Test
    void rejectsQuestionsLongerThanTheAssistantLimit() {
        AIService service = offlineService();
        String question = "س".repeat(1501);

        assertThrows(IllegalArgumentException.class, () -> service.ask(student, question));
    }

    /** بينشئ خدمة أوفلاين بإعداد ثابت عشان الاختبارات ما تعتمدش على إعدادات الجهاز. */
    private AIService offlineService() {
        return new AIService(database, new PortalService(database),
                new AIService.AISettings("", "https://example.invalid/v1/chat/completions",
                        "test-model", "openai"));
    }

    /** بيضيف إجابة FAQ تجريبية للاختبار الحالي. */
    private void addKnowledgeEntry(String category, String question, String answer, String keywords)
            throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO knowledge_base(category, question, answer, keywords) VALUES(?, ?, ?, ?)")) {
            insert.setString(1, category);
            insert.setString(2, question);
            insert.setString(3, answer);
            insert.setString(4, keywords);
            insert.executeUpdate();
        }
    }

    /** بيضيف طلبًا بعلامة مميزة لاختبار حدود بيانات الطالب. */
    private void addStudentRequest(long studentId, String requestType) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_requests(student_id, request_type, details) VALUES(?, ?, ?)")) {
            insert.setLong(1, studentId);
            insert.setString(2, requestType);
            insert.setString(3, "تفاصيل تجريبية");
            insert.executeUpdate();
        }
    }
}
