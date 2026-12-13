// CubeSolver - self-contained two-phase (Kociemba) Rubik's cube solver.
//
// Input: 54 facelets in URFDLB order (9 per face, Kociemba layout), each a face letter
// U/R/F/D/L/B naming the face whose centre has that colour. Output: moves like "R U' F2".
// Tables are built once (about 1-2 s on a phone); each solve then takes well under a second.

package com.meta.wearable.dat.externalsampleapps.cameraaccess.cube;

import java.util.ArrayDeque;
import java.util.Arrays;

public final class CubeSolver {

  // ---------- cube model ----------

  private static final int[][] CORNER_FACELET = {
    {8, 9, 20}, {6, 18, 38}, {0, 36, 47}, {2, 45, 11},
    {29, 26, 15}, {27, 44, 24}, {33, 53, 42}, {35, 17, 51}
  };
  private static final int[][] CORNER_COLOR = {
    {0, 1, 2}, {0, 2, 4}, {0, 4, 5}, {0, 5, 1}, {3, 2, 1}, {3, 4, 2}, {3, 5, 4}, {3, 1, 5}
  };
  private static final int[][] EDGE_FACELET = {
    {5, 10}, {7, 19}, {3, 37}, {1, 46}, {32, 16}, {28, 25},
    {30, 43}, {34, 52}, {23, 12}, {21, 41}, {50, 39}, {48, 14}
  };
  private static final int[][] EDGE_COLOR = {
    {0, 1}, {0, 2}, {0, 4}, {0, 5}, {3, 1}, {3, 2}, {3, 4}, {3, 5}, {2, 1}, {2, 4}, {5, 4}, {5, 1}
  };
  private static final String FACES = "URFDLB";

  static final class Cubie {
    final int[] cp = new int[8], co = new int[8], ep = new int[12], eo = new int[12];

    Cubie() {
      for (int i = 0; i < 8; i++) cp[i] = i;
      for (int i = 0; i < 12; i++) ep[i] = i;
    }

    Cubie(int[] cp, int[] co, int[] ep, int[] eo) {
      System.arraycopy(cp, 0, this.cp, 0, 8);
      System.arraycopy(co, 0, this.co, 0, 8);
      System.arraycopy(ep, 0, this.ep, 0, 12);
      System.arraycopy(eo, 0, this.eo, 0, 12);
    }

    Cubie copy() {
      return new Cubie(cp, co, ep, eo);
    }

    /** this = this * b (apply move b after this). */
    void multiply(Cubie b) {
      int[] ncp = new int[8], nco = new int[8], nep = new int[12], neo = new int[12];
      for (int i = 0; i < 8; i++) {
        ncp[i] = cp[b.cp[i]];
        nco[i] = (co[b.cp[i]] + b.co[i]) % 3;
      }
      for (int i = 0; i < 12; i++) {
        nep[i] = ep[b.ep[i]];
        neo[i] = (eo[b.ep[i]] + b.eo[i]) % 2;
      }
      System.arraycopy(ncp, 0, cp, 0, 8);
      System.arraycopy(nco, 0, co, 0, 8);
      System.arraycopy(nep, 0, ep, 0, 12);
      System.arraycopy(neo, 0, eo, 0, 12);
    }

    int twist() {
      int r = 0;
      for (int i = 0; i < 7; i++) r = r * 3 + co[i];
      return r;
    }

    int flip() {
      int r = 0;
      for (int i = 0; i < 11; i++) r = r * 2 + eo[i];
      return r;
    }

    /** Positions of the four slice edges (FR, FL, BL, BR); 0 when all are in the slice. */
    int slice() {
      int a = 0, x = 0;
      for (int j = 11; j >= 0; j--) {
        if (ep[j] >= 8) {
          a += binom(11 - j, x + 1);
          x++;
        }
      }
      return a;
    }

    int cornerPerm() {
      return rank(cp, 0, 8, 0);
    }

    int udEdgePerm() {
      return rank(ep, 0, 8, 0);
    }

    int slicePerm() {
      return rank(ep, 8, 4, 8);
    }

    String toFacelets() {
      char[] f = new char[54];
      for (int i = 0; i < 6; i++) f[9 * i + 4] = FACES.charAt(i);
      for (int i = 0; i < 8; i++)
        for (int n = 0; n < 3; n++)
          f[CORNER_FACELET[i][(n + co[i]) % 3]] = FACES.charAt(CORNER_COLOR[cp[i]][n]);
      for (int i = 0; i < 12; i++)
        for (int n = 0; n < 2; n++)
          f[EDGE_FACELET[i][(n + eo[i]) % 2]] = FACES.charAt(EDGE_COLOR[ep[i]][n]);
      return new String(f);
    }
  }

  private static int binom(int n, int k) {
    if (k > n || k < 0) return 0;
    int r = 1;
    for (int i = 0; i < k; i++) r = r * (n - i) / (i + 1);
    return r;
  }

  /** Lehmer rank of a[from..from+len) whose values are offset..offset+len-1. */
  private static int rank(int[] a, int from, int len, int offset) {
    int r = 0;
    for (int i = 0; i < len; i++) {
      int smaller = 0;
      for (int j = i + 1; j < len; j++) if (a[from + j] < a[from + i]) smaller++;
      r = r * (len - i) + smaller;
    }
    return r;
  }

  // Basic quarter turns U R F D L B ("replaced by" form).
  private static final Cubie[] BASIC = {
    new Cubie(
        new int[] {3, 0, 1, 2, 4, 5, 6, 7}, new int[8],
        new int[] {3, 0, 1, 2, 4, 5, 6, 7, 8, 9, 10, 11}, new int[12]),
    new Cubie(
        new int[] {4, 1, 2, 0, 7, 5, 6, 3}, new int[] {2, 0, 0, 1, 1, 0, 0, 2},
        new int[] {8, 1, 2, 3, 11, 5, 6, 7, 4, 9, 10, 0}, new int[12]),
    new Cubie(
        new int[] {1, 5, 2, 3, 0, 4, 6, 7}, new int[] {1, 2, 0, 0, 2, 1, 0, 0},
        new int[] {0, 9, 2, 3, 4, 8, 6, 7, 1, 5, 10, 11},
        new int[] {0, 1, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0}),
    new Cubie(
        new int[] {0, 1, 2, 3, 5, 6, 7, 4}, new int[8],
        new int[] {0, 1, 2, 3, 5, 6, 7, 4, 8, 9, 10, 11}, new int[12]),
    new Cubie(
        new int[] {0, 2, 6, 3, 4, 1, 5, 7}, new int[] {0, 1, 2, 0, 0, 2, 1, 0},
        new int[] {0, 1, 10, 3, 4, 5, 9, 7, 8, 2, 6, 11}, new int[12]),
    new Cubie(
        new int[] {0, 1, 3, 7, 4, 5, 2, 6}, new int[] {0, 0, 1, 2, 0, 0, 2, 1},
        new int[] {0, 1, 2, 11, 4, 5, 6, 10, 8, 9, 3, 7},
        new int[] {0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 1}),
  };

  /** 18 moves: index = face*3 + (power-1). */
  static final Cubie[] MOVES = new Cubie[18];

  static {
    for (int f = 0; f < 6; f++) {
      Cubie c = new Cubie();
      for (int p = 0; p < 3; p++) {
        c.multiply(BASIC[f]);
        MOVES[f * 3 + p] = c.copy();
      }
    }
  }

  private static final int[] PHASE2_MOVES = {0, 1, 2, 9, 10, 11, 4, 7, 13, 16};

  static String moveName(int m) {
    return FACES.charAt(m / 3) + (m % 3 == 0 ? "" : m % 3 == 1 ? "2" : "'");
  }

  // ---------- tables ----------

  private interface Coord {
    int get(Cubie c);
  }

  /** Move table built by BFS from solved, so no inverse coordinate functions are needed. */
  private static int[][] moveTable(int size, Coord coord, int[] moves) {
    int[][] table = new int[size][18];
    Cubie[] rep = new Cubie[size];
    ArrayDeque<Cubie> queue = new ArrayDeque<>();
    Cubie start = new Cubie();
    rep[coord.get(start)] = start;
    queue.add(start);
    while (!queue.isEmpty()) {
      Cubie c = queue.poll();
      int from = coord.get(c);
      for (int m : moves) {
        Cubie n = c.copy();
        n.multiply(MOVES[m]);
        int to = coord.get(n);
        table[from][m] = to;
        if (rep[to] == null) {
          rep[to] = n;
          queue.add(n);
        }
      }
    }
    return table;
  }

  private static byte[] pruneTable(int[][] mtA, int sizeA, int[][] mtB, int sizeB, int[] moves) {
    byte[] t = new byte[sizeA * sizeB];
    Arrays.fill(t, (byte) -1);
    t[0] = 0;
    int[] queue = new int[sizeA * sizeB];
    int head = 0, tail = 0;
    queue[tail++] = 0;
    while (head < tail) {
      int idx = queue[head++];
      int a = idx / sizeB, b = idx % sizeB;
      byte d = t[idx];
      for (int m : moves) {
        int n = mtA[a][m] * sizeB + mtB[b][m];
        if (t[n] < 0) {
          t[n] = (byte) (d + 1);
          queue[tail++] = n;
        }
      }
    }
    return t;
  }

  private static volatile boolean ready;
  private static int[][] twistMove, flipMove, sliceMove, cpMove, udMove, spMove;
  private static byte[] twistSlicePrune, flipSlicePrune, cpSpPrune, udSpPrune;

  /** Builds the tables; call once in the background. Safe to call again. */
  public static synchronized void init() {
    if (ready) return;
    int[] all = new int[18];
    for (int i = 0; i < 18; i++) all[i] = i;
    twistMove = moveTable(2187, Cubie::twist, all);
    flipMove = moveTable(2048, Cubie::flip, all);
    sliceMove = moveTable(495, Cubie::slice, all);
    cpMove = moveTable(40320, Cubie::cornerPerm, PHASE2_MOVES);
    udMove = moveTable(40320, Cubie::udEdgePerm, PHASE2_MOVES);
    spMove = moveTable(24, Cubie::slicePerm, PHASE2_MOVES);
    twistSlicePrune = pruneTable(twistMove, 2187, sliceMove, 495, all);
    flipSlicePrune = pruneTable(flipMove, 2048, sliceMove, 495, all);
    cpSpPrune = pruneTable(cpMove, 40320, spMove, 24, PHASE2_MOVES);
    udSpPrune = pruneTable(udMove, 40320, spMove, 24, PHASE2_MOVES);
    ready = true;
  }

  // ---------- facelets -> cubie, with checks ----------

  /** Thrown with a plain-English reason when the scanned colours cannot be a real cube. */
  public static final class InvalidCubeException extends Exception {
    public InvalidCubeException(String msg) {
      super(msg);
    }
  }

  static Cubie fromFacelets(String s) throws InvalidCubeException {
    if (s.length() != 54) throw new InvalidCubeException("Need 54 stickers.");
    int[] f = new int[54];
    int[] count = new int[6];
    for (int i = 0; i < 54; i++) {
      f[i] = FACES.indexOf(s.charAt(i));
      if (f[i] < 0) throw new InvalidCubeException("Unknown colour.");
      count[f[i]]++;
    }
    for (int i = 0; i < 6; i++) {
      if (f[9 * i + 4] != i) throw new InvalidCubeException("Centre colours are mixed up.");
      if (count[i] != 9) throw new InvalidCubeException("Each colour must appear 9 times.");
    }
    int[] cp = new int[8], co = new int[8], ep = new int[12], eo = new int[12];
    boolean[] usedC = new boolean[8], usedE = new boolean[12];
    for (int i = 0; i < 8; i++) {
      int ori = 0;
      while (ori < 3 && f[CORNER_FACELET[i][ori]] != 0 && f[CORNER_FACELET[i][ori]] != 3) ori++;
      if (ori == 3) throw new InvalidCubeException("A corner has no top or bottom colour.");
      int c1 = f[CORNER_FACELET[i][(ori + 1) % 3]], c2 = f[CORNER_FACELET[i][(ori + 2) % 3]];
      int found = -1;
      for (int j = 0; j < 8; j++)
        if (CORNER_COLOR[j][1] == c1 && CORNER_COLOR[j][2] == c2
            && CORNER_COLOR[j][0] == f[CORNER_FACELET[i][ori]]) found = j;
      if (found < 0 || usedC[found]) throw new InvalidCubeException("A corner piece is wrong.");
      usedC[found] = true;
      cp[i] = found;
      co[i] = ori;
    }
    for (int i = 0; i < 12; i++) {
      int a = f[EDGE_FACELET[i][0]], b = f[EDGE_FACELET[i][1]];
      int found = -1;
      for (int j = 0; j < 12; j++) {
        if (EDGE_COLOR[j][0] == a && EDGE_COLOR[j][1] == b) {
          found = j;
          eo[i] = 0;
        } else if (EDGE_COLOR[j][0] == b && EDGE_COLOR[j][1] == a) {
          found = j;
          eo[i] = 1;
        }
      }
      if (found < 0 || usedE[found]) throw new InvalidCubeException("An edge piece is wrong.");
      usedE[found] = true;
      ep[i] = found;
    }
    int twistSum = 0, flipSum = 0;
    for (int v : co) twistSum += v;
    for (int v : eo) flipSum += v;
    if (twistSum % 3 != 0) throw new InvalidCubeException("A corner looks twisted.");
    if (flipSum % 2 != 0) throw new InvalidCubeException("An edge looks flipped.");
    if (parity(cp) != parity(ep)) throw new InvalidCubeException("Two pieces look swapped.");
    return new Cubie(cp, co, ep, eo);
  }

  private static int parity(int[] p) {
    int s = 0;
    for (int i = 0; i < p.length; i++)
      for (int j = i + 1; j < p.length; j++) if (p[j] < p[i]) s++;
    return s % 2;
  }

  // ---------- search ----------

  private final Cubie start;
  private final int[] moves = new int[40];
  private int maxTotal;
  private long deadline;
  private int[] solution;

  private CubeSolver(Cubie start) {
    this.start = start;
  }

  /**
   * Solves a cube given as 54 facelet letters. Returns moves separated by spaces ("" if already
   * solved).
   */
  public static String solve(String facelets) throws InvalidCubeException {
    init();
    CubeSolver s = new CubeSolver(fromFacelets(facelets));
    // Look for a short solution first; fall back to any solution.
    int[] sol = s.search(22, 2500);
    if (sol == null) sol = s.search(30, 30000);
    if (sol == null) throw new InvalidCubeException("Could not find a solution.");
    StringBuilder sb = new StringBuilder();
    for (int m : sol) {
      if (sb.length() > 0) sb.append(' ');
      sb.append(moveName(m));
    }
    return sb.toString();
  }

  private int[] search(int maxTotal, long timeoutMs) {
    this.maxTotal = maxTotal;
    this.deadline = System.currentTimeMillis() + timeoutMs;
    this.solution = null;
    int tw = start.twist(), fl = start.flip(), sl = start.slice();
    for (int depth = 0; depth <= maxTotal && solution == null; depth++) {
      if (phase1(tw, fl, sl, 0, depth, -1)) break;
      if (System.currentTimeMillis() > deadline) return null;
    }
    return solution;
  }

  private boolean phase1(int tw, int fl, int sl, int n, int depth, int last) {
    if (depth == 0) {
      if (tw == 0 && fl == 0 && sl == 0) {
        // A phase-1 ending in a phase-2 move would have been found shorter already.
        if (n > 0 && isPhase2Move(moves[n - 1]) && n > 0) return false;
        return phase2Start(n);
      }
      return false;
    }
    if (System.currentTimeMillis() > deadline) return false;
    if (Math.max(twistSlicePrune[tw * 495 + sl], flipSlicePrune[fl * 495 + sl]) > depth) {
      return false;
    }
    for (int m = 0; m < 18; m++) {
      if (!allowed(m, last)) continue;
      moves[n] = m;
      if (phase1(twistMove[tw][m], flipMove[fl][m], sliceMove[sl][m], n + 1, depth - 1, m)) {
        return true;
      }
    }
    return false;
  }

  private static boolean isPhase2Move(int m) {
    int f = m / 3;
    return f == 0 || f == 3 || m % 3 == 1;
  }

  private static boolean allowed(int m, int last) {
    if (last < 0) return true;
    int f = m / 3, lf = last / 3;
    if (f == lf) return false;
    return !(f % 3 == lf % 3 && f < lf); // order opposite faces (U before D, etc.)
  }

  private boolean phase2Start(int n1) {
    Cubie c = start.copy();
    for (int i = 0; i < n1; i++) c.multiply(MOVES[moves[i]]);
    int cp = c.cornerPerm(), ud = c.udEdgePerm(), sp = c.slicePerm();
    int last = n1 > 0 ? moves[n1 - 1] : -1;
    for (int d2 = 0; d2 <= maxTotal - n1; d2++) {
      if (phase2(cp, ud, sp, n1, d2, last)) {
        solution = Arrays.copyOf(moves, n1 + d2);
        return true;
      }
    }
    return false;
  }

  private boolean phase2(int cp, int ud, int sp, int n, int depth, int last) {
    if (depth == 0) return cp == 0 && ud == 0 && sp == 0;
    if (Math.max(cpSpPrune[cp * 24 + sp], udSpPrune[ud * 24 + sp]) > depth) return false;
    for (int m : PHASE2_MOVES) {
      if (!allowed(m, last)) continue;
      moves[n] = m;
      if (phase2(cpMove[cp][m], udMove[ud][m], spMove[sp][m], n + 1, depth - 1, m)) return true;
    }
    return false;
  }
}
