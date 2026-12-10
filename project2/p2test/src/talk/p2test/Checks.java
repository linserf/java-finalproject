package talk.p2test;

import java.util.LinkedHashMap;
import java.util.Map;

import talk.common.Common;

/** 测试共用的解析与断言辅助。 */
public final class Checks {

    private Checks() {
    }

    /** users 报文的载荷是 "user:nick,user:nick"，返回有序 map。 */
    public static Map<String, String> parseUsers(String[] usersLine) {
        Map<String, String> map = new LinkedHashMap<>();
        if (usersLine == null || usersLine.length < 2 || usersLine[1].isEmpty()) {
            return map;
        }
        for (String item : usersLine[1].split(Common.ITEM_DELIMITER)) {
            String[] kv = item.split(Common.FIELD_DELIMITER);
            if (kv.length >= 2) {
                map.put(kv[0], kv[1]);
            } else if (kv.length == 1) {
                map.put(kv[0], "");
            }
        }
        return map;
    }

    public static String render(String[] fields) {
        return fields == null ? "（超时未收到）" : String.join("|", fields);
    }
}
