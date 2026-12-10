package airline.optest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * P1-T06：有同步保护与移除关键同步保护的受控对照实验。
 * 两个版本除 synchronized 修饰符外逐行相同，负载参数完全一致。
 * 无同步版本仅用于对照，不是提交实现。
 */
public final class T06RaceCompare {

    private static final int SEATS = 100;
    private static final int BOOKERS = 400;
    private static final int CANCELERS = 20;
    private static final int ROUNDS = 10;
    private static final long TIMEOUT_MS = 8_000L;

    private static final class Summary {
        String label;
        int rounds;
        int violatedRounds;
        int timeoutRounds;
        int checkFailTotal;
        int crashTotal;
        long maxElapsed;
        final Map<Integer, Integer> successDistribution = new TreeMap<>();
        final Map<String, Integer> crashDetail = new LinkedHashMap<>();
        final List<String> violationMessages = new ArrayList<>();
    }

    public static void main(String[] args) {
        System.out.println("===== P1-T06 同步 / 无同步受控对照实验 =====");
        System.out.println("负载：座位 " + SEATS + "，只订票乘客 " + BOOKERS + "，订票后退票乘客 " + CANCELERS
                + "，启动间隔 0ms，每版本 " + ROUNDS + " 轮，单轮超时 " + TIMEOUT_MS + "ms");
        System.out.println("两版本除 synchronized 修饰符外逐行相同；每次操作后均调用 check() 校验不变量。");
        System.out.println();

        Summary sync = runAll("Flight（提交版本，synchronized）", true);
        Summary noSync = runAll("NoSyncFlight（已移除 synchronized，仅对照）", false);

        System.out.println();
        System.out.println("===== 对照结果 =====");
        System.out.printf("%-46s %4s %8s %6s %10s %12s %s%n",
                "实现", "轮数", "不变量违反", "超时", "check失败", "运行时异常", "订票成功次数分布");
        printRow(sync);
        printRow(noSync);
        System.out.println();
        System.out.println("同步版本不变量违反的轮次：" + (sync.violatedRounds == 0 ? "无" : sync.violationMessages));
        System.out.println("无同步版本不变量违反的轮次：" + (noSync.violatedRounds == 0 ? "无" : noSync.violationMessages));
        System.out.println("无同步版本异常明细：" + (noSync.crashDetail.isEmpty() ? "无" : noSync.crashDetail));
        System.out.println();
        System.out.println("说明：");
        System.out.println("1. NoSyncFlight 仅用于本轮对照实验，不代表最终实现；提交版本是 Flight。");
        System.out.println("2. 未观察到竞态不等于不存在竞态；本实验复现失败的部分同样按实际结果记录。");
        System.out.println("3. 同步版本多轮通过不构成对所有线程调度下正确性的证明，仍需结合锁对象、临界区与状态不变量分析。");
        System.out.println("4. 线程调度与运行环境会影响竞态出现概率，因此每轮的具体数值可能不同。");
    }

    private static void printRow(Summary s) {
        System.out.printf("%-46s %4d %8d %6d %10d %12d %s%n",
                s.label, s.rounds, s.violatedRounds, s.timeoutRounds, s.checkFailTotal, s.crashTotal,
                s.successDistribution);
    }

    private static Summary runAll(String label, boolean synchronizedVersion) {
        Summary s = new Summary();
        s.label = label;
        s.rounds = ROUNDS;
        System.out.println("--- 对照组：" + label + " ---");
        for (int round = 1; round <= ROUNDS; round++) {
            Target target = synchronizedVersion ? new SyncTarget(SEATS) : new NoSyncFlight(SEATS);
            Driver.Result r = Driver.run(target, BOOKERS, CANCELERS, 0L, TIMEOUT_MS);
            if (r.timedOut) {
                s.timeoutRounds++;
                System.out.printf("第 %02d 轮：超时未完成（疑似在损坏的集合结构中长时间循环）%n", round);
                continue;
            }
            boolean invariant = r.finalCheckOk && r.available + r.orders == SEATS;
            if (!invariant) {
                s.violatedRounds++;
                String msg = "第 " + round + " 轮 A=" + r.available + ", B=" + r.orders + ", A+B="
                        + (r.available + r.orders) + "，校验 " + (r.finalCheckOk ? "通过" : r.finalCheckMsg);
                s.violationMessages.add(msg);
                System.out.println(msg);
            } else {
                System.out.printf("第 %02d 轮：成功=%d 失败=%d 退票=%d 余票=%d 订单=%d 不变量=通过 耗时=%dms%n",
                        round, r.counters.bookOk.get(), r.counters.bookFail.get(),
                        r.counters.cancelOk.get(), r.available, r.orders, r.elapsedMs);
            }
            s.successDistribution.merge(r.counters.bookOk.get(), 1, Integer::sum);
            s.checkFailTotal += r.counters.checkFail.get();
            s.crashTotal += r.counters.crashesTotal();
            r.counters.crashes.forEach((k, v) -> s.crashDetail.merge(k, v.get(), Integer::sum));
            s.maxElapsed = Math.max(s.maxElapsed, r.elapsedMs);
        }
        System.out.println();
        return s;
    }
}
