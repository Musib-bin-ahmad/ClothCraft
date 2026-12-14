package com.clothcraft.service;

import com.clothcraft.exception.InvalidMeasurementException;
import com.clothcraft.model.Size;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SizeRecommenderTest {

    private final SizeRecommender recommender = new SizeRecommender();

    @Test
    void smallPerson() throws InvalidMeasurementException {
        assertEquals(Size.S, recommender.recommend(158, 50, 38));
    }

    @Test
    void averagePerson() throws InvalidMeasurementException {
        assertEquals(Size.M, recommender.recommend(172, 68, 44));
    }

    @Test
    void largePerson() throws InvalidMeasurementException {
        assertEquals(Size.L, recommender.recommend(182, 80, 47));
    }

    @Test
    void veryLargePerson() throws InvalidMeasurementException {
        assertEquals(Size.XXL, recommender.recommend(200, 120, 55));
    }

    @Test
    void shoulderWidthCountsMost() throws InvalidMeasurementException {
        // tall and heavy-ish but narrow shoulders: index 0.5*0 + 0.3*2 + 0.2*2 = 1.0 -> M
        assertEquals(Size.M, recommender.recommend(180, 80, 40));
    }

    @Test
    void outOfRangeValuesAreRejected() {
        assertThrows(InvalidMeasurementException.class, () -> recommender.recommend(100, 70, 45));
        assertThrows(InvalidMeasurementException.class, () -> recommender.recommend(175, 500, 45));
        assertThrows(InvalidMeasurementException.class, () -> recommender.recommend(175, 70, 10));
    }

    @Test
    void textInput() throws InvalidMeasurementException {
        assertEquals(Size.M, recommender.recommend("172", "68,5", " 44 "));
        assertThrows(InvalidMeasurementException.class, () -> recommender.recommend("", "70", "45"));
        assertThrows(InvalidMeasurementException.class, () -> recommender.recommend("abc", "70", "45"));
    }
}
