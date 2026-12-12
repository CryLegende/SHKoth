package org.Cry_Legende.sHKoth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RecordPersoTest {

    @Test
    void premierRecord() {
        RecordPerso.Resultat r = RecordPerso.decider(null, 17);
        assertEquals(RecordPerso.Genre.PREMIER, r.genre());
        assertEquals(17, r.record());
        assertEquals(RecordPerso.Genre.PREMIER, RecordPerso.decider(0, 5).genre());
    }

    @Test
    void recordBattu() {
        RecordPerso.Resultat r = RecordPerso.decider(10, 11);
        assertEquals(RecordPerso.Genre.BATTU, r.genre());
        assertEquals(11, r.record());
    }

    @Test
    void recordGardeEgaliteComprise() {
        assertEquals(10, RecordPerso.decider(10, 10).record());
        assertEquals(RecordPerso.Genre.GARDE, RecordPerso.decider(10, 10).genre());
        assertEquals(RecordPerso.Genre.GARDE, RecordPerso.decider(10, 3).genre());
        assertEquals(10, RecordPerso.decider(10, 3).record());
    }
}
