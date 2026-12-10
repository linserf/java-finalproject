package talk.p2test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import talk.common.Common;

/**
 * P2-T01～T05、T07 的协议级场景，以及 P2-T06 的重启后校验。
 * 用法：
 *   java talk.p2test.P2Scenario main     服务器已启动、数据库为新库
 *   java talk.p2test.P2Scenario restart  服务器重启后再运行
 */
public final class P2Scenario {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 8888;

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) throws Exception {
        String phase = args.length > 0 ? args[0] : "main";
        System.out.println("===== P2 协议级测试：" + ("main".equals(phase) ? "第一阶段（T01～T05、T07）" : "重启后阶段（T06）") + " =====");
        if ("main".equals(phase)) {
            mainPhase();
        } else {
            restartPhase();
        }
        System.out.println();
        System.out.println("断言合计：通过 " + pass + " 项，未通过 " + fail + " 项");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void mainPhase() throws Exception {
        loginRejections();

        ProtocolClient alice = new ProtocolClient("Alice", HOST, PORT);
        ProtocolClient bob = new ProtocolClient("Bob", HOST, PORT);
        ProtocolClient charlie = new ProtocolClient("Charlie", HOST, PORT);

        // ---------- P2-T01 / T02 登录与在线列表 ----------
        alice.send(Common.LOGIN, "Alice", "password1");
        String[] okA = alice.awaitType(Common.LOGOK, 3000);
        check("P2-T01 Alice 正确信息登录成功", okA != null && "Alice".equals(okA[1]), Checks.render(okA));
        Map<String, String> usersA = Checks.parseUsers(alice.awaitType(Common.USERS, 3000));
        check("P2-T02 登录后在线列表只有 Alice，且带昵称",
                usersA.size() == 1 && usersA.containsKey("Alice"), "users=" + usersA);
        alice.awaitType(Common.GROUPS, 2000);

        bob.send(Common.LOGIN, "Bob", "password2");
        String[] okB = bob.awaitType(Common.LOGOK, 3000);
        check("P2-T02 Bob 登录成功", okB != null && "Bob".equals(okB[1]), Checks.render(okB));
        Map<String, String> usersA2 = Checks.parseUsers(alice.awaitType(Common.USERS, 3000));
        Map<String, String> usersB2 = Checks.parseUsers(bob.awaitType(Common.USERS, 3000));
        check("P2-T02 Alice 看到 Bob 上线（含昵称 Bread）",
                usersA2.size() == 2 && "Bread".equals(usersA2.get("Bob")), "users=" + usersA2);
        check("P2-T02 Bob 看到在线列表", usersB2.size() == 2, "users=" + usersB2);

        charlie.send(Common.LOGIN, "Charlie", "password3");
        String[] okC = charlie.awaitType(Common.LOGOK, 3000);
        check("P2-T02 Charlie 登录成功", okC != null && "Charlie".equals(okC[1]), Checks.render(okC));
        Map<String, String> usersA3 = Checks.parseUsers(alice.awaitType(Common.USERS, 3000));
        Map<String, String> usersB3 = Checks.parseUsers(bob.awaitType(Common.USERS, 3000));
        Map<String, String> usersC3 = Checks.parseUsers(charlie.awaitType(Common.USERS, 3000));
        check("P2-T02 三个客户端同时在线且列表一致",
                usersA3.size() == 3 && usersB3.size() == 3 && usersC3.size() == 3
                        && usersA3.keySet().equals(usersB3.keySet())
                        && usersB3.keySet().equals(usersC3.keySet()),
                "Alice=" + usersA3 + " Bob=" + usersB3 + " Charlie=" + usersC3);

        try (ProtocolClient dup = new ProtocolClient("duplicate-Alice", HOST, PORT)) {
            dup.send(Common.LOGIN, "Alice", "password1");
            String[] rejected = dup.awaitType(Common.LOGFAIL, 3000);
            check("P2-T01 同一账号重复登录被拒绝",
                    rejected != null && rejected.length >= 2 && "用户已登录，不能重复登录".equals(rejected[1]),
                    Checks.render(rejected));
        }

        // ---------- P2-T03 定向私聊 ----------
        alice.send(Common.CHAT, "Bob", "T03-private-from-Alice");
        String[] msgB = bob.awaitType(Common.MSG, 3000);
        check("P2-T03 目标客户端 Bob 收到私聊",
                msgB != null && msgB.length >= 3 && "Alice".equals(msgB[1]) && "T03-private-from-Alice".equals(msgB[2]),
                Checks.render(msgB));
        String[] leakC = charlie.expectSilent(Common.MSG, 700);
        check("P2-T03 无关客户端 Charlie 未收到该私聊", leakC == null, Checks.render(leakC));

        // 发给不存在的用户
        alice.send(Common.CHAT, "Nobody", "to-nobody");
        String[] notFound = alice.awaitType(Common.CHATFAIL, 3000);
        check("P2-T01/F03 接收者不存在时返回 chatfail",
                notFound != null && notFound.length >= 2 && "接收者不存在".equals(notFound[1]),
                Checks.render(notFound));

        // ---------- P2-T04 三个客户端交错通信 ----------
        bob.send(Common.CHAT, "Charlie", "T04-B-to-C");
        String[] toC = charlie.awaitType(Common.MSG, 3000);
        check("P2-T04 Bob→Charlie 送达", toC != null && "Bob".equals(toC[1]) && "T04-B-to-C".equals(toC[2]),
                Checks.render(toC));
        String[] leakA = alice.expectSilent(Common.MSG, 500);
        check("P2-T04 无关客户端 Alice 未收到 Bob→Charlie", leakA == null, Checks.render(leakA));

        charlie.send(Common.CHAT, "Alice", "T04-C-to-A");
        String[] toA1 = alice.awaitType(Common.MSG, 3000);
        check("P2-T04 Charlie→Alice 送达", toA1 != null && "Charlie".equals(toA1[1]) && "T04-C-to-A".equals(toA1[2]),
                Checks.render(toA1));

        alice.send(Common.CHAT, "Charlie", "T04-A-to-C");
        String[] toC2 = charlie.awaitType(Common.MSG, 3000);
        check("P2-T04 Alice→Charlie 送达", toC2 != null && "Alice".equals(toC2[1]) && "T04-A-to-C".equals(toC2[2]),
                Checks.render(toC2));

        bob.send(Common.CHAT, "Alice", "T04-B-to-A");
        String[] toA2 = alice.awaitType(Common.MSG, 3000);
        check("P2-T04 Bob→Alice 送达", toA2 != null && "Bob".equals(toA2[1]) && "T04-B-to-A".equals(toA2[2]),
                Checks.render(toA2));

        // ---------- P2-T05 客户端退出 ----------
        charlie.goodbye();
        Map<String, String> usersA4 = Checks.parseUsers(alice.awaitType(Common.USERS, 4000));
        Map<String, String> usersB4 = Checks.parseUsers(bob.awaitType(Common.USERS, 4000));
        check("P2-T05 Charlie 退出后在线列表被更新",
                usersA4.size() == 2 && usersB4.size() == 2 && !usersA4.containsKey("Charlie"),
                "Alice=" + usersA4 + " Bob=" + usersB4);

        bob.send(Common.CHAT, "Alice", "T05-after-Charlie-left");
        String[] after = alice.awaitType(Common.MSG, 3000);
        check("P2-T05 其他客户端继续正常工作",
                after != null && "Bob".equals(after[1]) && "T05-after-Charlie-left".equals(after[2]),
                Checks.render(after));

        // ---------- P2-T07 历史查询 ----------
        // 服务器把「转发」与「写库」放在同一条消息处理里，先转发后写库；
        // 这里稍等片刻，避免查询在写库完成之前发出而漏掉刚发送的那条。
        Thread.sleep(400);
        alice.send(Common.HISTORY, "");
        List<String[]> history = alice.collectHistory(4000);
        Set<String> contents = contents(history);
        check("P2-T07 历史查询返回 Alice 参与的私聊",
                contents.contains("T03-private-from-Alice") && contents.contains("T04-C-to-A")
                        && contents.contains("T04-A-to-C") && contents.contains("T04-B-to-A")
                        && contents.contains("T05-after-Charlie-left"),
                "条数=" + history.size() + "，内容=" + contents);
        check("P2-T07 不返回与自己无关的私聊（T04-B-to-C）",
                !contents.contains("T04-B-to-C"), "内容=" + contents);
        boolean scopeOk = !history.isEmpty();
        for (String[] row : history) {
            if (row.length < 5 || (!"Alice".equals(row[1]) && !"Alice".equals(row[2]))) {
                scopeOk = false;
            }
        }
        check("P2-T07 每条记录的发送者或接收者都是 Alice，且字段完整", scopeOk, "条数=" + history.size());

        printTranscript(alice);
        printTranscript(bob);
        alice.goodbye();
        bob.goodbye();
        Thread.sleep(400);
    }

    /** 服务器重启后：登录并查询历史，验证持久化。 */
    private static void restartPhase() throws Exception {
        ProtocolClient alice = new ProtocolClient("Alice", HOST, PORT);
        alice.send(Common.LOGIN, "Alice", "password1");
        String[] ok = alice.awaitType(Common.LOGOK, 3000);
        check("P2-T06 重启后 Alice 仍可登录", ok != null && "Alice".equals(ok[1]), Checks.render(ok));
        alice.awaitType(Common.USERS, 3000);
        alice.awaitType(Common.GROUPS, 2000);

        alice.send(Common.HISTORY, "");
        List<String[]> history = alice.collectHistory(4000);
        Set<String> contents = contents(history);
        for (String expected : new String[]{"T03-private-from-Alice", "T04-C-to-A", "T04-A-to-C",
                "T04-B-to-A", "T05-after-Charlie-left"}) {
            check("P2-T06 重启后仍能查到消息 " + expected, contents.contains(expected), "内容=" + contents);
        }
        check("P2-T06 重启后 Alice 的历史仍不含 Bob→Charlie （共 " + history.size() + " 条）",
                !contents.contains("T04-B-to-C"), "内容=" + contents);
        printTranscript(alice);
        alice.goodbye();
        Thread.sleep(300);
    }

    // ---------- 辅助 ----------

    private static void loginRejections() throws Exception {
        try (ProtocolClient bad = new ProtocolClient("bad-password", HOST, PORT)) {
            bad.send(Common.LOGIN, "Alice", "wrong-password");
            String[] f = bad.awaitType(Common.LOGFAIL, 3000);
            check("P2-T01 错误密码被拒绝",
                    f != null && f.length >= 2 && "用户名或密码错误".equals(f[1]), Checks.render(f));
        }
        try (ProtocolClient unknown = new ProtocolClient("unknown-user", HOST, PORT)) {
            unknown.send(Common.LOGIN, "Nobody", "password1");
            String[] f = unknown.awaitType(Common.LOGFAIL, 3000);
            check("P2-T01 不存在的用户被拒绝",
                    f != null && f.length >= 2 && "用户名或密码错误".equals(f[1]), Checks.render(f));
        }
        try (ProtocolClient malformed = new ProtocolClient("malformed", HOST, PORT)) {
            malformed.send("hello", "not-a-login");
            String[] f = malformed.awaitType(Common.LOGFAIL, 3000);
            check("P2-T01 首条报文不是 login 时被拒绝",
                    f != null && f.length >= 2 && "无效登录消息".equals(f[1]), Checks.render(f));
        }
        try (ProtocolClient shortLogin = new ProtocolClient("short-login", HOST, PORT)) {
            shortLogin.send(Common.LOGIN, "Alice");
            String[] f = shortLogin.awaitType(Common.LOGFAIL, 3000);
            check("P2-T01 登录报文缺字段时被拒绝",
                    f != null && f.length >= 2 && "无效登录消息".equals(f[1]), Checks.render(f));
        }
    }

    static void check(String label, boolean condition, String detail) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + label + "  (" + detail + ")");
        if (condition) {
            pass++;
        } else {
            fail++;
        }
    }

    private static Set<String> contents(List<String[]> rows) {
        Set<String> set = new TreeSet<>();
        for (String[] row : rows) {
            if (row.length >= 4) {
                set.add(row[3]);
            }
        }
        return set;
    }

    private static void printTranscript(ProtocolClient c) {
        System.out.println();
        System.out.println("[" + c.label() + "] 本次连接收到的全部报文：");
        List<String> lines = new ArrayList<>(c.received());
        if (lines.isEmpty()) {
            System.out.println("  （无）");
        }
        for (String line : lines) {
            System.out.println("  " + line);
        }
    }
}
