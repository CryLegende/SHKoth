package org.Cry_Legende.sHKoth;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepriseTest {

    private static final String U1 = "0ee1b3a0-1111-3333-8888-000000000001";
    private static final String U2 = "0ee1b3a0-1111-3333-8888-000000000002";

    @Test
    void lignesNormales() {
        Reprise.Resultat r = Reprise.lire(List.of(U1 + ";1751835000000", U2 + ";1765563000123"));
        assertEquals(2, r.lignes().size());
        assertEquals(UUID.fromString(U1), r.lignes().get(0).uuid());
        assertEquals(1751835000000L, r.lignes().get(0).horodatage());
        assertEquals("", r.lignes().get(0).zone());
        assertTrue(r.rejetees().isEmpty());
    }

    @Test
    void enTeteCommentairesEtLignesVidesIgnores() {
        Reprise.Resultat r = Reprise.lire(List.of("uuid;horodatage_ms", "", "# victoires reprises", "  ", U1 + ";1751835000000"));
        assertEquals(1, r.lignes().size());
        assertTrue(r.rejetees().isEmpty());
    }

    @Test
    void marqueDOrdreOctetsEtEspaces() {
        Reprise.Resultat r = Reprise.lire(List.of("\uFEFF" + U1 + " ; 1751835000000 ;Temple"));
        assertEquals(1, r.lignes().size());
        assertEquals("Temple", r.lignes().get(0).zone());
    }

    @Test
    void lignesIllisiblesRejeteesAvecLeurNumero() {
        Reprise.Resultat r = Reprise.lire(List.of(U1 + ";1751835000000", "pas-un-uuid;123", U2 + ";abc", U2 + ";0", U2));
        assertEquals(1, r.lignes().size());
        assertEquals(4, r.rejetees().size());
        assertTrue(r.rejetees().get(0).startsWith("ligne 2"), r.rejetees().get(0));
    }

    @Test
    void zoneTropLongueCoupee() {
        Reprise.Resultat r = Reprise.lire(List.of(U1 + ";1751835000000;" + "z".repeat(100)));
        assertEquals(64, r.lignes().get(0).zone().length());
    }
}
