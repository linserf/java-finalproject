package airline.optest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 并发负载驱动，复现 App + Passenger 的行为：
 * 先启动退票乘客组，再按 spacingMs 间隔逐个启动只订票的乘客；
 * 每个乘客订票（退票乘客随后 yield + 退票），每次操作后调用 check() 校验不变量，
 * 与 Passenger.run() 的顺序一致。
 */
public final class Driver {

    public static final class Counters {
        public final AtomicInteger bookOk = new AtomicInteger();
        public final AtomicInteger bookFail = new AtomicInteger();
        public final AtomicInteger cancelOk = new AtomicInteger();
        public final AtomicInteger cancelFail = new AtomicInteger();
        public final AtomicInteger checkFail = new AtomicInteger();
        public final Map<String, AtomicInteger> crashes = new ConcurrentHashMap<>();

        void crash(Throwable t) {
            crashes.computeIfAbsent(t.getClass().getSimpleName(), k -> new AtomicInteger()).incrementAndGet();
        }

        public int crashesTotal() {
            int n = 0;
            for (AtomicInteger v : crashes.values()) {
                n += v.get();
            }
            return n;
        }

        public String crashDetail() {
            if (crashes.isEmpty()) {
                return "无";
            }
            StringBuilder sb = new StringBuilder();
            crashes.forEach((k, v) -> sb.append(k).append('×').append(v.get()).append(' '));
            return sb.toString().trim();
        }
    }

    public static final class Result {
        public final Counters counters = new Counters();
        public boolean finalCheckOk;
        public String finalCheckMsg = "";
        public int available = -1;
        public int orders = -1;
        public String stateReadError = null;
        public boolean timedOut;
        public long elapsedMs;
    }

    private Driver() {
    }

    public static Result run(Target target, int bookers, int cancelers, long spacingMs, long timeoutMs) {
        Result r = new Result();
        Thread runner = new Thread(() -> runInner(target, bookers, cancelers, spacingMs, r), "round-runner");
        runner.setDaemon(true);
        long t0 = System.nanoTime();
        runner.start();
        try {
            runner.join(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        r.elapsedMs = (System.nanoTime() - t0) / 1_000_000L;
        if (runner.isAlive()) {
            r.timedOut = true;
        }
        return r;
    }

    private static void runInner(Target target, int bookers, int cancelers, long spacingMs, Result r) {
        Counters c = r.counters;
        List<Thread> threads = new ArrayList<>(bookers + cancelers);

        for (int i = 0; i < cancelers; i++) {
            final String id = "C" + i;
            Thread t = new Thread(() -> passenger(target, id, true, c), "passenger-" + id);
            t.setDaemon(true);
            threads.add(t);
            t.start();
        }

        for (int i = 0; i < bookers; i++) {
            final String id = "B" + i;
            Thread t = new Thread(() -> passenger(target, id, false, c), "passenger-" + id);
            t.setDaemon(true);
            threads.add(t);
            if (spacingMs > 0) {
                try {
                    Thread.sleep(spacingMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            t.start();
        }

        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 所有乘客线程结束后再读状态，保证读到的是同一时刻的一致快照
        try {
            target.check();
            r.finalCheckOk = true;
        } catch (RuntimeException e) {
            r.finalCheckOk = false;
            r.finalCheckMsg = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        try {
            r.available = target.available();
            r.orders = target.orders();
        } catch (RuntimeException e) {
            r.stateReadError = e.getClass().getSimpleName();
        }
    }

    private static void passenger(Target target, String id, boolean willCancel, Counters c) {
        try {
            if (target.book(id)) {
                c.bookOk.incrementAndGet();
            } else {
                c.bookFail.incrementAndGet();
            }
            target.check();
        } catch (IllegalStateException e) {
            c.checkFail.incrementAndGet();
        } catch (RuntimeException e) {
            c.crash(e);
        }

        if (!willCancel) {
            return;
        }
        Thread.yield();
        try {
            if (target.cancel(id)) {
                c.cancelOk.incrementAndGet();
            } else {
                c.cancelFail.incrementAndGet();
            }
            target.check();
        } catch (IllegalStateException e) {
            c.checkFail.incrementAndGet();
        } catch (RuntimeException e) {
            c.crash(e);
        }
    }
}
