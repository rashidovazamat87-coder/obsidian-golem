package uz.azamat.realphone;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/** Game logic only; drawing is done by the phone screen. */
public class Games {
    private static final Random R = new Random();

    public static class Snake {
        static final int W = 14, H = 16;
        final LinkedList<int[]> body = new LinkedList<>();
        int dx = 1, dy, fx, fy, score;
        private int lastDx = 1, lastDy;
        boolean over;
        private long last;

        Snake() {
            body.add(new int[]{4, 8});
            body.add(new int[]{3, 8});
            food();
        }

        private void food() {
            do {
                fx = R.nextInt(W);
                fy = R.nextInt(H);
            } while (on(fx, fy));
        }

        private boolean on(int x, int y) {
            for (int[] p : body) if (p[0] == x && p[1] == y) return true;
            return false;
        }

        void turn(int x, int y) {
            if (x != -lastDx || y != -lastDy) {
                dx = x;
                dy = y;
            }
        }

        void update() {
            if (over || System.currentTimeMillis() - last < 220) return;
            last = System.currentTimeMillis();
            lastDx = dx;
            lastDy = dy;
            int x = body.getFirst()[0] + dx, y = body.getFirst()[1] + dy;
            boolean eat = x == fx && y == fy;
            if (!eat) body.removeLast();
            if (x < 0 || y < 0 || x >= W || y >= H || on(x, y)) {
                over = true;
                return;
            }
            body.addFirst(new int[]{x, y});
            if (eat) {
                score++;
                food();
            }
        }
    }

    public static class Tetris {
        static final int W = 10, H = 18;
        private static final int[][][] SHAPES = {
                {{0, 1}, {1, 1}, {2, 1}, {3, 1}}, {{1, 0}, {2, 0}, {1, 1}, {2, 1}},
                {{1, 0}, {0, 1}, {1, 1}, {2, 1}}, {{1, 0}, {2, 0}, {0, 1}, {1, 1}},
                {{0, 0}, {1, 0}, {1, 1}, {2, 1}}, {{0, 0}, {0, 1}, {1, 1}, {2, 1}},
                {{2, 0}, {0, 1}, {1, 1}, {2, 1}}};
        static final int[] COLORS = {0xFF29B6F6, 0xFFFFCA28, 0xFFAB47BC, 0xFF66BB6A, 0xFFEF5350, 0xFF5C6BC0, 0xFFFF7043};
        final int[][] board = new int[H][W];
        int[][] piece;
        int kind, px, py, score;
        boolean over;
        private long last;

        Tetris() { spawn(); }

        private void spawn() {
            kind = R.nextInt(SHAPES.length);
            piece = new int[4][];
            for (int i = 0; i < 4; i++) piece[i] = SHAPES[kind][i].clone();
            px = 3;
            py = 0;
            if (!fits(piece, px, py)) over = true;
        }

        private boolean fits(int[][] p, int x, int y) {
            for (int[] c : p) {
                int cx = x + c[0], cy = y + c[1];
                if (cx < 0 || cx >= W || cy < 0 || cy >= H || board[cy][cx] != 0) return false;
            }
            return true;
        }

        void move(int d) { if (!over && fits(piece, px + d, py)) px += d; }

        void rotate() {
            if (over || kind == 1) return;
            int n = kind == 0 ? 3 : 2;
            int[][] r = new int[4][];
            for (int i = 0; i < 4; i++) r[i] = new int[]{n - piece[i][1], piece[i][0]};
            for (int kick : new int[]{0, -1, 1, -2, 2}) {
                if (fits(r, px + kick, py)) {
                    piece = r;
                    px += kick;
                    return;
                }
            }
        }

        void drop() {
            if (over) return;
            while (fits(piece, px, py + 1)) py++;
            lock();
        }

        void update() {
            if (over || System.currentTimeMillis() - last < Math.max(150, 600 - score * 15)) return;
            last = System.currentTimeMillis();
            if (fits(piece, px, py + 1)) py++;
            else lock();
        }

        private void lock() {
            for (int[] c : piece) board[py + c[1]][px + c[0]] = COLORS[kind];
            for (int y = H - 1; y >= 0; y--) {
                boolean full = true;
                for (int x = 0; x < W; x++) full &= board[y][x] != 0;
                if (!full) continue;
                for (int k = y; k > 0; k--) board[k] = board[k - 1].clone();
                board[0] = new int[W];
                score++;
                y++;
            }
            spawn();
        }
    }

    public static class Game2048 {
        final int[] cells = new int[16];
        int score;
        boolean over;

        Game2048() {
            add();
            add();
        }

        private void add() {
            List<Integer> free = new ArrayList<>();
            for (int i = 0; i < 16; i++) if (cells[i] == 0) free.add(i);
            if (!free.isEmpty()) cells[free.get(R.nextInt(free.size()))] = R.nextInt(10) == 0 ? 4 : 2;
        }

        /** 0 up, 1 right, 2 down, 3 left */
        void move(int dir) {
            boolean moved = false;
            for (int line = 0; line < 4; line++) {
                int[] idx = new int[4];
                for (int k = 0; k < 4; k++) {
                    idx[k] = dir == 0 ? k * 4 + line : dir == 2 ? (3 - k) * 4 + line : dir == 3 ? line * 4 + k : line * 4 + 3 - k;
                }
                int[] out = new int[4];
                int n = 0;
                boolean merged = false;
                for (int k = 0; k < 4; k++) {
                    int v = cells[idx[k]];
                    if (v == 0) continue;
                    if (n > 0 && out[n - 1] == v && !merged) {
                        out[n - 1] *= 2;
                        score += out[n - 1];
                        merged = true;
                    } else {
                        out[n++] = v;
                        merged = false;
                    }
                }
                for (int k = 0; k < 4; k++) {
                    moved |= cells[idx[k]] != out[k];
                    cells[idx[k]] = out[k];
                }
            }
            if (moved) add();
            over = true;
            for (int i = 0; i < 16; i++) {
                if (cells[i] == 0 || (i % 4 < 3 && cells[i] == cells[i + 1]) || (i < 12 && cells[i] == cells[i + 4])) over = false;
            }
        }
    }

    public static class Flappy {
        double y = 60, v, pipe = 120;
        int gap = 40, score;
        boolean over;
        private long last;

        void jump() { if (!over) v = -3.2; }

        void update(int w, int h) {
            long now = System.currentTimeMillis();
            if (over || now - last < 40) return;
            last = now;
            v += 0.35;
            y += v;
            pipe -= 2.2;
            if (pipe < 0) {
                pipe = w - 16;
                gap = 10 + R.nextInt(Math.max(1, h - 70));
                score++;
            }
            boolean atPipe = pipe < 35 && pipe + 14 > 24;
            if (y < 0 || y > h - 8 || (atPipe && (y < gap || y + 8 > gap + 48))) over = true;
        }
    }

    /** White (positive) is the player, black (negative) the phone. No castling or en passant. */
    public static class Chess {
        final int[] b = new int[64]; // 1 pawn 2 knight 3 bishop 4 rook 5 queen 6 king
        int selected = -1;
        String result = "";
        private long thinkAt;

        Chess() {
            int[] back = {4, 2, 3, 5, 6, 3, 2, 4};
            for (int i = 0; i < 8; i++) {
                b[i] = -back[i];
                b[8 + i] = -1;
                b[48 + i] = 1;
                b[56 + i] = back[i];
            }
        }

        void tap(int sq) {
            if (!result.isEmpty() || thinkAt != 0) return;
            if (b[sq] > 0) {
                selected = sq;
            } else if (selected >= 0) {
                for (int[] m : legal(1)) {
                    if (m[0] == selected && m[1] == sq) {
                        apply(m);
                        selected = -1;
                        thinkAt = System.currentTimeMillis() + 500;
                        break;
                    }
                }
            }
        }

        void update() {
            if (thinkAt == 0 || System.currentTimeMillis() < thinkAt) return;
            thinkAt = 0;
            List<int[]> moves = legal(-1);
            if (moves.isEmpty()) {
                result = inCheck(-1) ? "Mot! Siz yutdingiz" : "Durang";
                return;
            }
            int best = Integer.MIN_VALUE;
            int[] pick = moves.get(0);
            for (int[] m : moves) {
                int got = apply(m);
                int worst = 0;
                List<int[]> reply = legal(1);
                for (int[] r : reply) worst = Math.max(worst, value(b[r[1]]));
                int score = value(got) * 10 - worst * 9 + R.nextInt(5);
                if (inCheck(1)) score += reply.isEmpty() ? 100000 : 3;
                undo(m, got);
                if (score > best) {
                    best = score;
                    pick = m;
                }
            }
            apply(pick);
            if (legal(1).isEmpty()) result = inCheck(1) ? "Mot! Telefon yutdi" : "Durang";
        }

        private static int value(int p) { return new int[]{0, 1, 3, 3, 5, 9, 100}[Math.abs(p)]; }

        /** returns the captured piece; remembers promotion through m[2] */
        private int apply(int[] m) {
            int got = b[m[1]];
            int p = b[m[0]];
            m[2] = p;
            if (Math.abs(p) == 1 && (m[1] < 8 || m[1] >= 56)) p *= 5;
            b[m[1]] = p;
            b[m[0]] = 0;
            return got;
        }

        private void undo(int[] m, int got) {
            b[m[0]] = m[2];
            b[m[1]] = got;
        }

        List<int[]> legal(int side) {
            List<int[]> out = new ArrayList<>();
            for (int[] m : pseudo(side)) {
                int got = apply(m);
                if (!inCheck(side)) out.add(m);
                undo(m, got);
            }
            return out;
        }

        private boolean inCheck(int side) {
            for (int[] m : pseudo(-side)) if (b[m[1]] == 6 * side) return true;
            return false;
        }

        private List<int[]> pseudo(int side) {
            List<int[]> out = new ArrayList<>();
            for (int s = 0; s < 64; s++) {
                if (b[s] * side <= 0) continue;
                int x = s % 8, y = s / 8, t = Math.abs(b[s]);
                if (t == 1) {
                    int d = -side, ny = y + d;
                    if (ny < 0 || ny > 7) continue;
                    if (b[ny * 8 + x] == 0) {
                        out.add(new int[]{s, ny * 8 + x, 0});
                        if (y == (side > 0 ? 6 : 1) && b[(y + 2 * d) * 8 + x] == 0) out.add(new int[]{s, (y + 2 * d) * 8 + x, 0});
                    }
                    for (int dx = -1; dx <= 1; dx += 2) {
                        int nx = x + dx;
                        if (nx >= 0 && nx < 8 && b[ny * 8 + nx] * side < 0) out.add(new int[]{s, ny * 8 + nx, 0});
                    }
                } else if (t == 2) {
                    steps(out, s, side, new int[][]{{1, 2}, {2, 1}, {-1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, -2}, {-2, -1}}, false);
                } else {
                    if (t == 3 || t >= 5) steps(out, s, side, new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}, t != 6);
                    if (t >= 4) steps(out, s, side, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}, t != 6);
                }
            }
            return out;
        }

        private void steps(List<int[]> out, int s, int side, int[][] dirs, boolean slide) {
            for (int[] d : dirs) {
                int x = s % 8 + d[0], y = s / 8 + d[1];
                while (x >= 0 && x < 8 && y >= 0 && y < 8) {
                    int to = y * 8 + x;
                    if (b[to] * side > 0) break;
                    out.add(new int[]{s, to, 0});
                    if (b[to] != 0 || !slide) break;
                    x += d[0];
                    y += d[1];
                }
            }
        }
    }
}
