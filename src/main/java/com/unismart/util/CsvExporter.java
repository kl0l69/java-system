package com.unismart.util;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** بيصدر بيانات الجداول لملف CSV يفتح العربي صح في برامج الجداول. */
public final class CsvExporter {
    /** بنمنع إنشاء نسخة من كلاس التصدير. */
    private CsvExporter() {
    }

    /** بيكتب العناوين والصفوف مع علامة UTF-8 عشان Excel يعرض العربي. */
    public static void export(Path path, List<String> headers, List<String[]> rows)
            throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            writer.write(makeRow(headers.toArray(new String[0])));
            writer.newLine();
            for (String[] row : rows) {
                writer.write(makeRow(row));
                writer.newLine();
            }
        }
    }

    /** بيحط علامات اقتباس حوالين الخانات عشان الفواصل جوه النص ما تلخبطش الأعمدة. */
    private static String makeRow(String[] values) {
        StringBuilder row = new StringBuilder();
        for (int index = 0; index < values.length; index++) {
            if (index > 0) row.append(',');
            String value = values[index] == null ? "" : values[index];
            row.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        return row.toString();
    }
}
