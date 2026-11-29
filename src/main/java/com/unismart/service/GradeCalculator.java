package com.unismart.service;

/** بيحسب مجموع الطالب والتقدير والمعدل من مكونات الدرجة. */
public final class GradeCalculator {
    /** بنمنع إنشاء نسخة من كلاس الحسابات الثابتة. */
    private GradeCalculator() {
    }

    /** بيحسب النتيجة ويتأكد إن كل جزء داخل الحد المسموح. */
    public static GradeResult calculate(double coursework, double practical, double finalExam) {
        checkRange(coursework, 30, "أعمال السنة");
        checkRange(practical, 20, "العملي");
        checkRange(finalExam, 50, "النهائي");
        double total = coursework + practical + finalExam;
        return new GradeResult(total, letterGrade(total), gradePoint(total));
    }

    /** بيرفض أي درجة أقل من صفر أو أعلى من الدرجة القصوى. */
    private static void checkRange(double score, double maximum, String label) {
        if (score < 0 || score > maximum) {
            throw new IllegalArgumentException("درجة " + label + " لازم تكون من 0 لـ " + (int) maximum);
        }
    }

    /** بيحدد التقدير الحرفي حسب مجموع الطالب من مية. */
    private static String letterGrade(double total) {
        if (total >= 95) return "A+";
        if (total >= 90) return "A";
        if (total >= 85) return "B+";
        if (total >= 80) return "B";
        if (total >= 75) return "C+";
        if (total >= 70) return "C";
        if (total >= 65) return "D+";
        if (total >= 60) return "D";
        return "F";
    }

    /** بيطلع معدل من أربعة مناسب للتقدير المحسوب. */
    private static double gradePoint(double total) {
        if (total >= 95) return 4.0;
        if (total >= 90) return 3.7;
        if (total >= 85) return 3.3;
        if (total >= 80) return 3.0;
        if (total >= 75) return 2.7;
        if (total >= 70) return 2.3;
        if (total >= 65) return 2.0;
        if (total >= 60) return 1.7;
        return 0.0;
    }

    /** شايل نتيجة الحساب في شكل بسيط يسهل استخدامه في الشاشة وقاعدة البيانات. */
    public record GradeResult(double total, String letterGrade, double gpa) {
    }
}
