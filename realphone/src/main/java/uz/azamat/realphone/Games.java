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

    public static class Pong {
        double x = 60, y = 60, vx = 1.6, vy = 2.0, youX = 50, botX = 50;
        int you, bot;
        private long last;

        void move(int d, int w) { youX = Math.max(0, Math.min(w - 28, youX + d)); }

        void update(int w, int h) {
            long now = System.currentTimeMillis();
            if (now - last < 30) return;
            last = now;
            x += vx;
            y += vy;
            if (x < 0 || x > w - 5) {
                vx = -vx;
                x = Math.max(0, Math.min(w - 5, x));
            }
            botX = Math.max(0, Math.min(w - 28, botX + Math.max(-1.3, Math.min(1.3, x - botX - 12))));
            if (vy > 0 && y >= h - 12 && y <= h - 6 && x + 5 >= youX && x <= youX + 28) {
                vy = -vy;
                vx = (x - youX - 12) / 6.0;
            }
            if (vy < 0 && y <= 8 && y >= 2 && x + 5 >= botX && x <= botX + 28) vy = -vy;
            if (y < -5 || y > h) {
                if (y < 0) you++;
                else bot++;
                x = w / 2.0;
                y = h / 2.0;
                vy = y < 0 ? 2 : -vy;
                vx = R.nextBoolean() ? 1.6 : -1.6;
            }
        }
    }

    public static class Mines {
        final boolean[] mine = new boolean[64], open = new boolean[64], flag = new boolean[64];
        boolean over, flagging;
        private boolean placed;

        int near(int i) {
            int n = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = i % 8 + dx, y = i / 8 + dy;
                    if (x >= 0 && x < 8 && y >= 0 && y < 8 && mine[y * 8 + x]) n++;
                }
            }
            return n;
        }

        boolean won() {
            for (int i = 0; i < 64; i++) if (!mine[i] && !open[i]) return false;
            return true;
        }

        void tap(int i) {
            if (over || open[i] || (placed && won())) return;
            if (flagging) {
                flag[i] = !flag[i];
                return;
            }
            if (flag[i]) return;
            if (!placed) { // the first tap is always safe
                placed = true;
                for (int n = 0; n < 10; ) {
                    int k = R.nextInt(64);
                    if (k != i && !mine[k]) {
                        mine[k] = true;
                        n++;
                    }
                }
            }
            if (mine[i]) {
                over = true;
                for (int k = 0; k < 64; k++) if (mine[k]) open[k] = true;
                return;
            }
            flood(i);
        }

        private void flood(int i) {
            if (open[i] || mine[i]) return;
            open[i] = true;
            if (near(i) != 0) return;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = i % 8 + dx, y = i / 8 + dy;
                    if (x >= 0 && x < 8 && y >= 0 && y < 8) flood(y * 8 + x);
                }
            }
        }
    }

    public static class XO {
        private static final int[][] LINES = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};
        final int[] b = new int[9];
        String result = "";

        void tap(int i) {
            if (!result.isEmpty() || b[i] != 0) return;
            b[i] = 1;
            if (check()) return;
            int k = finish(2);              // win
            if (k < 0) k = finish(1);       // or block
            if (k < 0 && b[4] == 0 && R.nextInt(4) > 0) k = 4;
            while (k < 0 || b[k] != 0) k = R.nextInt(9);
            b[k] = 2;
            check();
        }

        private int finish(int who) {
            for (int[] l : LINES) {
                int n = 0, empty = -1;
                for (int c : l) {
                    if (b[c] == who) n++;
                    else if (b[c] == 0) empty = c;
                }
                if (n == 2 && empty >= 0) return empty;
            }
            return -1;
        }

        private boolean check() {
            for (int[] l : LINES) {
                if (b[l[0]] != 0 && b[l[0]] == b[l[1]] && b[l[1]] == b[l[2]]) {
                    result = b[l[0]] == 1 ? "Siz yutdingiz!" : "Telefon yutdi";
                    return true;
                }
            }
            for (int v : b) if (v == 0) return false;
            result = "Durang";
            return true;
        }
    }

    public static class Memory {
        final int[] cards = new int[16];
        private final boolean[] found = new boolean[16];
        private int a = -1, c = -1;
        private long hideAt;
        int tries;

        Memory() {
            for (int i = 0; i < 16; i++) cards[i] = i / 2;
            for (int i = 15; i > 0; i--) {
                int j = R.nextInt(i + 1), t = cards[i];
                cards[i] = cards[j];
                cards[j] = t;
            }
        }

        boolean shown(int i) { return found[i] || i == a || i == c; }

        boolean done() {
            for (boolean f : found) if (!f) return false;
            return true;
        }

        void tap(int i) {
            if (shown(i) || c >= 0) return;
            if (a < 0) {
                a = i;
                return;
            }
            c = i;
            tries++;
            if (cards[a] == cards[c]) {
                found[a] = found[c] = true;
                a = c = -1;
            } else {
                hideAt = System.currentTimeMillis() + 800;
            }
        }

        void update() { if (c >= 0 && System.currentTimeMillis() > hideAt) a = c = -1; }
    }

    public static class Race {
        int lane = 1, score;
        double road;
        boolean over;
        final List<double[]> others = new ArrayList<>(); // {lane, y}
        private long last;
        private int wait;

        void steer(int d) { if (!over) lane = Math.max(0, Math.min(2, lane + d)); }

        void update(int h) {
            long now = System.currentTimeMillis();
            if (over || now - last < 33) return;
            last = now;
            double speed = 2.2 + Math.min(3, score * 0.1);
            road += speed;
            if (--wait <= 0) {
                others.add(new double[]{R.nextInt(3), -20});
                wait = Math.max(18, 40 - score);
            }
            for (int i = others.size() - 1; i >= 0; i--) {
                double[] o = others.get(i);
                o[1] += speed;
                if ((int) o[0] == lane && o[1] + 20 > h - 24 && o[1] < h - 4) over = true;
                if (o[1] > h - 4) {
                    others.remove(i);
                    score++;
                }
            }
        }
    }

    public static class Space {
        double x = 70;
        int score;
        boolean over;
        final List<double[]> shots = new ArrayList<>(), rocks = new ArrayList<>();
        private long last;
        private int tick;

        void move(int d, int w) { x = Math.max(8, Math.min(w - 8, x + d)); }

        void update(int w, int h) {
            long now = System.currentTimeMillis();
            if (over || now - last < 33) return;
            last = now;
            tick++;
            if (tick % 9 == 0) shots.add(new double[]{x, h - 20});
            if (tick % Math.max(14, 34 - score / 3) == 0) rocks.add(new double[]{8 + R.nextInt(Math.max(1, w - 16)), 0});
            for (double[] s : shots) s[1] -= 5;
            shots.removeIf(s -> s[1] < 0);
            for (int i = rocks.size() - 1; i >= 0; i--) {
                double[] r = rocks.get(i);
                r[1] += 1.2 + Math.min(2, score * 0.05);
                if (r[1] > h - 10) {
                    over = true;
                    return;
                }
                for (int k = shots.size() - 1; k >= 0; k--) {
                    if (Math.abs(shots.get(k)[0] - r[0]) < 8 && shots.get(k)[1] <= r[1] + 10) {
                        shots.remove(k);
                        rocks.remove(i);
                        score++;
                        break;
                    }
                }
            }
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
