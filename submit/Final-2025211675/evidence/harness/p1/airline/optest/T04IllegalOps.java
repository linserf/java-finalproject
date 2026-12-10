package airline.optest;

/**
 * P1-T04：未订票乘客退票、同一订单重复退票等非法操作是否改变共享状态。
 * 全部为单线程顺序调用，直接作用于提交版本的 airline.Flight，不引入并发因素，
 * 目的是把「非法操作」这一条路径单独隔离出来观察。
 */
public final class T04IllegalOps {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) {
        System.out.println("===== P1-T04 非法退票 / 重复退票专项测试 =====");
        System.out.println("被测实现：" + new SyncTarget(1).name());
        System.out.println("测量量：A = 剩余座位数，B = 当前有效订单数，C = 总座位数");
        System.out.println();

        scenarioA();
        System.out.println();
        scenarioB();
        System.out.println();
        System.out.println("断言合计：通过 " + pass + " 项，未通过 " + fail + " 项");
        System.out.println(fail == 0 ? "结论：非法/重复退票未改变共享状态" : "结论：存在不通过项，需排查");
        if (fail != 0) {
            System.exit(1);
        }
    }

    /** 场景 A：未售罄时的非法/重复退票与非法参数。 */
    private static void scenarioA() {
        System.out.println("--- 场景 A：20 座位，未售罄 ---");
        SyncTarget t = new SyncTarget(20);
        show("初始状态", t);

        boolean booked = t.book("A");
        expect("book(\"A\") 返回 true", booked, "实际 " + booked);
        show("订票后", t);

        boolean cancelled = t.cancel("A");
        expect("cancel(\"A\") 首次退票返回 true", cancelled, "实际 " + cancelled);
        show("首次退票后", t);

        boolean repeatCancel = t.cancel("A");
        expect("cancel(\"A\") 重复退票返回 false", !repeatCancel, "实际 " + repeatCancel);
        expectState("重复退票后状态不变", t, 20, 0);

        boolean ghostCancel = t.cancel("Z");
        expect("cancel(\"Z\") 未订票退票返回 false", !ghostCancel, "实际 " + ghostCancel);
        expectState("未订票退票后状态不变", t, 20, 0);

        boolean nullBook = t.book(null);
        expect("book(null) 返回 false", !nullBook, "实际 " + nullBook);
        expectState("非法参数后状态不变", t, 20, 0);

        expectCheck("场景 A 结束时 check() 通过", t);

        System.out.println("累计计数（预期 Success=1, BookFail=1, CancelFail=2, Cancel=1）：");
        t.printStatistics();
    }

    /** 场景 B：售罄后的非法/重复退票，以及合法退票释放的座位能否被再次使用。 */
    private static void scenarioB() {
        System.out.println("--- 场景 B：20 座位，先售罄，再尝试非法退票 ---");
        SyncTarget t = new SyncTarget(20);
        int okCount = 0;
        for (int i = 0; i < 20; i++) {
            if (t.book("P" + i)) {
                okCount++;
            }
        }
        expect("20 名乘客订票全部成功", okCount == 20, "实际成功 " + okCount + " 次");
        expectState("售罄后", t, 0, 20);

        boolean overflowBook = t.book("P20");
        expect("售罄后 book(\"P20\") 返回 false", !overflowBook, "实际 " + overflowBook);
        expectState("余票不足时状态不变", t, 0, 20);

        boolean ghostCancel = t.cancel("Z");
        expect("售罄后 cancel(\"Z\") 未订票退票返回 false", !ghostCancel, "实际 " + ghostCancel);
        expectState("售罄时非法退票不增加余票", t, 0, 20);

        boolean cancelled = t.cancel("P0");
        expect("cancel(\"P0\") 合法退票返回 true", cancelled, "实际 " + cancelled);
        expectState("合法退票后座位被释放", t, 1, 19);

        boolean repeatCancel = t.cancel("P0");
        expect("cancel(\"P0\") 再次退票返回 false", !repeatCancel, "实际 " + repeatCancel);
        expectState("重复退票不再增加余票", t, 1, 19);

        boolean rebook = t.book("P20");
        expect("合法退票释放的座位可被后续订票使用", rebook, "实际 " + rebook);
        expectState("再订票后重新售罄", t, 0, 20);

        expectCheck("场景 B 结束时 check() 通过", t);

        System.out.println("累计计数（预期 Success=21, BookFail=1, CancelFail=2, Cancel=1）：");
        t.printStatistics();
    }

    private static void expect(String label, boolean condition, String detail) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + label + "  (" + detail + ")");
        if (condition) {
            pass++;
        } else {
            fail++;
        }
    }

    private static void expectState(String label, SyncTarget t, int expectedAvailable, int expectedOrders) {
        int a = t.available();
        int b = t.orders();
        boolean ok = a == expectedAvailable && b == expectedOrders;
        expect(label, ok, "预期 A=" + expectedAvailable + ", B=" + expectedOrders + "；实际 A=" + a + ", B=" + b);
    }

    private static void expectCheck(String label, SyncTarget t) {
        try {
            t.check();
            expect(label, true, "未抛出 IllegalStateException");
        } catch (IllegalStateException e) {
            expect(label, false, e.getMessage());
        }
    }

    private static void show(String label, SyncTarget t) {
        int a = t.available();
        int b = t.orders();
        System.out.println("    " + label + "：A=" + a + ", B=" + b + ", A+B=" + (a + b));
    }
}
