package com.unismart.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** اختبارات حدود الدرجات والتقدير والمعدل في الكنترول. */
class GradeCalculatorTest {
    /** بيتأكد إن مجموع وتقدير ومعدل الطالب بيتحسبوا من الدرجات الثلاثة. */
    @Test
    void calculatesTotalGradeAndGpa() {
        GradeCalculator.GradeResult result = GradeCalculator.calculate(28, 18, 49);
        assertEquals(95, result.total());
        assertEquals("A+", result.letterGrade());
        assertEquals(4.0, result.gpa());
    }

    /** بيرفض درجة أعمال سنة أعلى من الحد الأقصى. */
    @Test
    void rejectsScoreAboveMaximum() {
        assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.calculate(31, 10, 40));
    }
}
