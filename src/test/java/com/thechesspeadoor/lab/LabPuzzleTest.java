package com.thechesspeadoor.lab;

import com.thechesspeadoor.chess.Engine;
import com.thechesspeadoor.chess.GameStatus;
import com.thechesspeadoor.chess.Move;
import com.thechesspeadoor.chess.Position;
import com.thechesspeadoor.chess.SearchResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The 4941 chain: the floor board must have exactly one mate in one, on a7 (Protocol F-92 number 49). */
class LabPuzzleTest {
    @Test
    void floorPuzzleHasUniqueMateInOneOnA7() {
        Position p = new Position(LabPuzzle.FLOOR_FEN);
        assertEquals(Position.WHITE, p.side);
        assertFalse(p.inCheck(), "White must not start in check");
        // Black must not be in check either (legal position)
        Position flipped = new Position(LabPuzzle.FLOOR_FEN.replace(" w ", " b "));
        assertFalse(flipped.inCheck(), "Black is in check in the puzzle position");
        List<String> mates = new ArrayList<>();
        for (int m : p.legalMoves()) {
            Position c = p.copy();
            c.makeMove(m);
            if (c.status() == GameStatus.CHECKMATE) mates.add(Move.toUci(m));
        }
        assertEquals(List.of("a1a7"), mates, "exactly one mate in one");
        assertEquals(LabPuzzle.MATE_SQUARE, mates.get(0).substring(2, 4));
        // the engine finds it too
        Engine e = new Engine(8, new Random(1));
        e.setUseBook(false);
        SearchResult r = e.search(p, 5000, 6);
        assertEquals("a1a7", r.uci());
        assertEquals(Engine.MATE - 1, r.score());
    }

    @Test
    void codeChain() {
        assertEquals(49, LabPuzzle.protocolF92("a7"));
        assertEquals(1, LabPuzzle.protocolF92("a1"));
        assertEquals(8, LabPuzzle.protocolF92("h1"));
        assertEquals(9, LabPuzzle.protocolF92("a2"));
        assertEquals(64, LabPuzzle.protocolF92("h8"));
        assertEquals("41", LabPuzzle.mirrored(LabPuzzle.SUBJECT_RANKING));
        assertEquals("4941", LabPuzzle.deriveStaffCode());
        assertEquals(LabPuzzle.STAFF_CODE, LabPuzzle.deriveStaffCode());
    }

    @Test
    void officeCodeIsTheNumberOfFirstMoves() {
        assertEquals(Integer.parseInt(LabPuzzle.OFFICE_CODE), new Position().legalMoves().length);
    }

    @Test
    void leverPatternIsSixteenInBinary() {
        int v = 0;
        for (boolean b : LabPuzzle.LEVER_PATTERN) v = v * 2 + (b ? 1 : 0);
        assertEquals(16, v);
    }

    @Test
    void knightPathIsTheOnlyTourOfItsSquares() {
        String[] path = LabPuzzle.KNIGHT_PATH;
        for (int i = 1; i < path.length; i++) {
            int dx = Math.abs(path[i].charAt(0) - path[i - 1].charAt(0));
            int dy = Math.abs(path[i].charAt(1) - path[i - 1].charAt(1));
            assertTrue((dx == 1 && dy == 2) || (dx == 2 && dy == 1), path[i - 1] + "-" + path[i]);
        }
        // count Hamiltonian knight paths over the path squares starting at the first one
        assertEquals(1, countPaths(path, path[0], new ArrayList<>(List.of(path[0]))));
        for (String d : LabPuzzle.KNIGHT_DECOYS) {
            for (String s : path) assertNotEquals(s, d);
        }
    }

    private static int countPaths(String[] squares, String at, List<String> used) {
        if (used.size() == squares.length) return 1;
        int n = 0;
        for (String s : squares) {
            if (used.contains(s)) continue;
            int dx = Math.abs(s.charAt(0) - at.charAt(0)), dy = Math.abs(s.charAt(1) - at.charAt(1));
            if ((dx == 1 && dy == 2) || (dx == 2 && dy == 1)) {
                used.add(s);
                n += countPaths(squares, s, used);
                used.remove(used.size() - 1);
            }
        }
        return n;
    }
}
