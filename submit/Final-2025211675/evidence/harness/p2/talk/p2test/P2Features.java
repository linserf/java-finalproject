package talk.p2test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import talk.common.Common;

/**
 * 扩展功能（L2）的协议级验证：
 *   EXT-01 JDBC 用户信息与昵称
 *   EXT-02 群聊（建群、群成员同步、群消息路由）
 *   EXT-03 离线消息（私聊离线保存与上线投递、群聊离线补发）
 * 用法：java talk.p2test.P2Features（服务器已启动，P2Scenario main 已跑过）
 */
public final class P2Features {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 8888;
    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("===== P2 扩展功能协议级测试：EXT-01 昵称 / EXT-02 群聊 / EXT-03 离线消息 =====");

        ProtocolClient alice = new ProtocolClient("Alice", HOST, PORT);
        ProtocolClient bob = new ProtocolClient("Bob", HOST, PORT);
        ProtocolClient charlie = new ProtocolClient("Charlie", HOST, PORT);
        login(alice, "Alice", "password1");
        login(bob, "Bob", "password2");
        login(charlie, "Charlie", "password3");
        drainUsers(alice);
        drainUsers(bob);
        drainUsers(charlie);

        // ---------- EXT-01 昵称 ----------
        System.out.println();
        System.out.println("--- EXT-01 昵称（JDBC user 表） ---");
        alice.send(Common.SETNICK, "AliceNew");
        String[] nickOk = alice.awaitType(Common.NICKOK, 3000);
        check("EXT-01 修改昵称成功，返回 nickok", nickOk != null && "AliceNew".equals(nickOk[1]), Checks.render(nickOk));
        Map<String, String> usersB = Checks.parseUsers(bob.awaitType(Common.USERS, 3000));
        check("EXT-01 昵称变更广播给其他客户端（Alice:AliceNew）",
                "AliceNew".equals(usersB.get("Alice")), "users=" + usersB);

        alice.send(Common.SETNICK, " ");
        String[] nickBad = alice.awaitType(Common.NICKFAIL, 3000);
        check("EXT-01 空昵称被拒绝", nickBad != null && nickBad.length >= 2, Checks.render(nickBad));
        alice.send(Common.SETNICK, "0123456789ABCDEFG");
        String[] nickLong = alice.awaitType(Common.NICKFAIL, 3000);
        check("EXT-01 超过 16 个字符的昵称被拒绝", nickLong != null && nickLong.length >= 2, Checks.render(nickLong));

        alice.send(Common.SETNICK, "Apple");
        String[] nickBack = alice.awaitType(Common.NICKOK, 3000);
        check("EXT-01 昵称可改回", nickBack != null && "Apple".equals(nickBack[1]), Checks.render(nickBack));
        bob.awaitType(Common.USERS, 2000);
        charlie.awaitType(Common.USERS, 2000);

        // ---------- EXT-02 群聊 ----------
        System.out.println();
        System.out.println("--- EXT-02 群聊（chatgroup / groupmember 表） ---");
        alice.send(Common.MAKEGROUP, "TestGroup", "Alice,Bob,Charlie");
        String[] groupOk = alice.awaitType(Common.GROUPOK, 3000);
        check("EXT-02 建群成功，返回 groupok|id|群名",
                groupOk != null && groupOk.length >= 3 && "TestGroup".equals(groupOk[2]), Checks.render(groupOk));
        String groupId = groupOk == null ? "0" : groupOk[1];
        String[] groupsB = bob.awaitType(Common.GROUPS, 3000);
        check("EXT-02 群成员收到群列表，含新群",
                groupsB != null && String.join("|", groupsB).contains("TestGroup"), Checks.render(groupsB));
        String[] groupsC = charlie.awaitType(Common.GROUPS, 3000);
        check("EXT-02 Charlie 也收到群列表",
                groupsC != null && String.join("|", groupsC).contains("TestGroup"), Checks.render(groupsC));

        bob.send(Common.GCHAT, groupId, "EXT02-B-to-group");
        String[] gmA = alice.awaitType(Common.GMSG, 3000);
        check("EXT-02 群消息送达群成员 Alice",
                gmA != null && gmA.length >= 4 && "Bob".equals(gmA[2]) && "EXT02-B-to-group".equals(gmA[3]),
                Checks.render(gmA));
        String[] gmC = charlie.awaitType(Common.GMSG, 3000);
        check("EXT-02 群消息送达群成员 Charlie",
                gmC != null && "Bob".equals(gmC[2]) && "EXT02-B-to-group".equals(gmC[3]), Checks.render(gmC));
        String[] selfEcho = bob.expectSilent(Common.GMSG, 500);
        check("EXT-02 发送者本人不会收到自己发的群消息", selfEcho == null, Checks.render(selfEcho));

        bob.send(Common.GCHAT, "999999", "to-missing-group");
        String[] gFail = bob.awaitType(Common.GCHATFAIL, 3000);
        check("EXT-02 向不存在的群发消息返回 gchatfail",
                gFail != null && gFail.length >= 2 && "您不是群成员或群不存在".equals(gFail[1]), Checks.render(gFail));

        // ---------- EXT-03 离线消息 ----------
        System.out.println();
        System.out.println("--- EXT-03 离线消息（message.delivered / user.lastlogintime） ---");
        charlie.goodbye();
        alice.awaitType(Common.USERS, 3000);
        bob.awaitType(Common.USERS, 3000);

        alice.send(Common.CHAT, "Charlie", "EXT03-offline-private");
        String[] offlineAck = alice.awaitType(Common.CHATOFFLINE, 3000);
        check("EXT-03 给离线用户发私聊，服务器返回 chatoffline 并落库",
                offlineAck != null && "Charlie".equals(offlineAck[1]), Checks.render(offlineAck));

        alice.send(Common.GCHAT, groupId, "EXT03-offline-group");
        String[] gmB = bob.awaitType(Common.GMSG, 3000);
        check("EXT-03 群里其他在线成员仍能收到群消息",
                gmB != null && "EXT03-offline-group".equals(gmB[3]), Checks.render(gmB));

        ProtocolClient charlie2 = new ProtocolClient("Charlie-重新登录", HOST, PORT);
        login(charlie2, "Charlie", "password3");
        String[] offMsg = charlie2.awaitType(Common.OFFMSG, 3000);
        check("EXT-03 重新登录后收到离线私聊（offmsg）",
                offMsg != null && offMsg.length >= 4 && "Alice".equals(offMsg[1])
                        && "EXT03-offline-private".equals(offMsg[2]), Checks.render(offMsg));
        String[] gOff = charlie2.awaitType(Common.GOFF, 3000);
        check("EXT-03 重新登录后收到离线群消息（goff）",
                gOff != null && gOff.length >= 5 && "Alice".equals(gOff[2])
                        && "EXT03-offline-group".equals(gOff[3]), Checks.render(gOff));

        charlie2.goodbye();
        Thread.sleep(300);
        ProtocolClient charlie3 = new ProtocolClient("Charlie-第三次登录", HOST, PORT);
        login(charlie3, "Charlie", "password3");
        String[] again = charlie3.expectSilent(Common.OFFMSG, 900);
        check("EXT-03 离线私聊只投递一次，再次登录不重复收到", again == null, Checks.render(again));

        // ---------- 历史查询包含群消息 ----------
        System.out.println();
        System.out.println("--- 群消息进入历史记录 ---");
        alice.send(Common.HISTORY, "");
        List<String[]> history = alice.collectHistory(4000);
        Set<String> contents = new TreeSet<>();
        for (String[] row : history) {
            if (row.length >= 4) {
                contents.add(row[3]);
            }
        }
        check("EXT-02/EXT-03 历史记录包含群消息",
                contents.contains("EXT02-B-to-group") && contents.contains("EXT03-offline-group"),
                "条数=" + history.size() + "，内容=" + contents);

        charlie3.goodbye();
        alice.goodbye();
        bob.goodbye();
        Thread.sleep(300);
        System.out.println();
        System.out.println("断言合计：通过 " + pass + " 项，未通过 " + fail + " 项");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void login(ProtocolClient c, String user, String pass) throws Exception {
        c.send(Common.LOGIN, user, pass);
        String[] ok = c.awaitType(Common.LOGOK, 3000);
        if (ok == null) {
            throw new IllegalStateException("login failed for " + user);
        }
        c.awaitType(Common.USERS, 2000);
        c.awaitType(Common.GROUPS, 2000);
    }

    /** 丢掉排队中的 USERS 广播，避免后续断言读到旧快照。 */
    private static void drainUsers(ProtocolClient c) throws Exception {
        while (c.awaitType(Common.USERS, 250) != null) {
            // 丢弃
        }
    }

    private static void check(String label, boolean condition, String detail) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + label + "  (" + detail + ")");
        if (condition) {
            pass++;
        } else {
            fail++;
        }
    }
}
