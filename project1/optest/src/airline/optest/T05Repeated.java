package airline.optest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * P1-T05：相同或不同输入条件下多次并发运行，检查不同线程执行顺序下的状态正确性。
 * 被测对象始终是提交版本的 airline.Flight；并发驱动复现 App + Passenger 的启动顺序。
 */
public final class T05Repeated {

    private record Group(String label, int seats, int bookers, int cancelers, long spacingMs, int rounds) {
    }

    public static void main(String[] args) {
        System.out.println("===== P1-T05 多次并发运行一致性测试 =====");
        System.out.println("被测实现：" + new SyncTarget(1).name());
        System.out.println("每轮判定标准：A + B = C、0 ≤ A ≤ C、B = 订票成功数 - 退票成功数、check() 不抛异常");
        System.out.println();

        List<Group> groups = List.of(
                new Group("A：T03 等价配置（20 座位 / 20 订票 / 5 退票 / 间隔 10ms）", 20, 20, 5, 10, 20),
                new Group("B：T01 等价配置（20 座位 / 10 订票 / 无退票 / 间隔 10ms）", 20, 10, 0, 10, 20),
                new Group("C：T02 等价配置（20 座位 / 50 订票 / 无退票 / 间隔 10ms）", 20, 50, 0, 10, 20),
                new Group("D：高竞争（5 座位 / 100 订票 / 10 退票 / 无间隔）", 5, 100, 10, 0, 20));

        List<String> verdicts = new ArrayList<>();
        for (Group g : groups) {
            verdicts.add(runGroup(g));
        }

        System.out.println();
        System.out.println("===== 汇总 =====");
        for (String v : verdicts) {
            System.out.println(v);
        }
        boolean allOk = verdicts.stream().allMatch(v -> v.contains("不变量违反 0 轮"));
        System.out.println(allOk
                ? "结论：四组输入条件下各 20 轮并发运行均满足状态不变量"
                : "结论：存在不满足不变量的运行轮次，需排查");
        if (!allOk) {
            System.exit(1);
        }
    }

    private static String runGroup(Group g) {
        System.out.println("--- " + g.label() + " ---");
        int violatedRounds = 0;
        int checkFailTotal = 0;
        int crashTotal = 0;
        int timeoutRounds = 0;
        Map<Integer, Integer> successDistribution = new TreeMap<>();
        Map<Integer, Integer> cancelDistribution = new TreeMap<>();
        Map<String, Integer> crashDetail = new LinkedHashMap<>();
        long maxElapsed = 0;

        for (int round = 1; round <= g.rounds(); round++) {
            Driver.Result r = Driver.run(new SyncTarget(g.seats()), g.bookers(), g.cancelers(), g.spacingMs(),
                    60_000L);
            if (r.timedOut) {
                timeoutRounds++;
                System.out.printf("第 %02d 轮：超时未完成%n", round);
                continue;
            }
            int a = r.available;
            int b = r.orders;
            int success = r.counters.bookOk.get();
            int cancelled = r.counters.cancelOk.get();
            boolean invariant = r.finalCheckOk && a + b == g.seats() && a >= 0 && a <= g.seats()
                    && b == success - cancelled;
            if (!invariant) {
                violatedRounds++;
                System.out.printf("第 %02d 轮：不变量未满足（A=%d, B=%d, 成功=%d, 退票=%d, 校验=%s）%n",
                        round, a, b, success, cancelled, r.finalCheckMsg);
            } else {
                System.out.printf("第 %02d 轮：成功=%d 失败=%d 退票=%d 退票失败=%d 余票=%d 订单=%d 不变量=通过 耗时=%dms%n",
                        round, success, r.counters.bookFail.get(), cancelled, r.counters.cancelFail.get(),
                        a, b, r.elapsedMs);
            }
            successDistribution.merge(success, 1, Integer::sum);
            cancelDistribution.merge(cancelled, 1, Integer::sum);
            checkFailTotal += r.counters.checkFail.get();
            crashTotal += r.counters.crashesTotal();
            r.counters.crashes.forEach((k, v) -> crashDetail.merge(k, v.get(), Integer::sum));
            maxElapsed = Math.max(maxElapsed, r.elapsedMs);
        }

        String line = String.format(
                "%-46s 不变量违反 %d 轮  超时 %d 轮  check 失败 %d 次  运行时异常 %d 次  订票成功分布 %s  退票分布 %s  最长单轮 %dms",
                g.label(), violatedRounds, timeoutRounds, checkFailTotal, crashTotal,
                successDistribution, cancelDistribution, maxElapsed);
        if (!crashDetail.isEmpty()) {
            line += "  异常明细 " + crashDetail;
        }
        System.out.println(line);
        System.out.println();
        return line;
    }
}
