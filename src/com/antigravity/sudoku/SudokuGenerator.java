package com.antigravity.sudoku;

import java.util.Random;

/**
 * Genera tableros de sudoku con solución única.
 */
public class SudokuGenerator {

    private final Random rnd = new Random();

    /**
     * @param clues número aproximado de pistas a dejar (mínimo; se intenta llegar a él).
     * @return {puzzle, solution} como arrays de 81 posiciones (0 = vacío).
     */
    public int[][] generate(int clues) {
        int[] solution = new int[81];
        fill(solution, 0);

        int[] puzzle = solution.clone();
        int[] order = new int[81];
        for (int i = 0; i < 81; i++) order[i] = i;
        shuffle(order);

        int filled = 81;
        for (int idx : order) {
            if (filled <= clues) break;
            int backup = puzzle[idx];
            puzzle[idx] = 0;
            if (countSolutions(puzzle.clone(), 2) != 1) {
                puzzle[idx] = backup;
            } else {
                filled--;
            }
        }
        return new int[][]{puzzle, solution};
    }

    private boolean fill(int[] g, int pos) {
        if (pos == 81) return true;
        if (g[pos] != 0) return fill(g, pos + 1);
        int[] nums = {1, 2, 3, 4, 5, 6, 7, 8, 9};
        shuffle(nums);
        for (int n : nums) {
            if (canPlace(g, pos, n)) {
                g[pos] = n;
                if (fill(g, pos + 1)) return true;
                g[pos] = 0;
            }
        }
        return false;
    }

    public static boolean canPlace(int[] g, int pos, int n) {
        int r = pos / 9, c = pos % 9;
        for (int i = 0; i < 9; i++) {
            if (g[r * 9 + i] == n || g[i * 9 + c] == n) return false;
        }
        int br = (r / 3) * 3, bc = (c / 3) * 3;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (g[(br + i) * 9 + bc + j] == n) return false;
            }
        }
        return true;
    }

    /** Cuenta soluciones hasta {@code limit}, eligiendo la celda con menos candidatos. */
    private int countSolutions(int[] g, int limit) {
        int best = -1, bestCount = 10;
        for (int p = 0; p < 81; p++) {
            if (g[p] != 0) continue;
            int cnt = 0;
            for (int n = 1; n <= 9; n++) if (canPlace(g, p, n)) cnt++;
            if (cnt == 0) return 0;
            if (cnt < bestCount) {
                bestCount = cnt;
                best = p;
                if (cnt == 1) break;
            }
        }
        if (best == -1) return 1;
        int total = 0;
        for (int n = 1; n <= 9; n++) {
            if (canPlace(g, best, n)) {
                g[best] = n;
                total += countSolutions(g, limit - total);
                g[best] = 0;
                if (total >= limit) break;
            }
        }
        return total;
    }

    private void shuffle(int[] a) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }
}
