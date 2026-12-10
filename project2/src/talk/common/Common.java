package talk.common;

import java.util.regex.Pattern;

public class Common {
    //每条消息一行，以\n结尾，每个字段用|分隔,报文大小写敏感，字段顺序敏感
    /**
     报文格式：
        类型码	字段顺序	                方向
        LOGIN	username|password	       客户端 → 服务器
        LOGOK	username	           服务器 → 客户端
        LOGFAIL	reason	               服务器 → 客户端
        USERS	username:nickname,...	 服务器 → 客户端
        CHAT	receiver|content	       客户端 → 服务器
        CHATFAIL	reason	               服务器 → 客户端
        MSG	    sender|content	            服务器 → 客户端
        GCHAT	     groupid|content	            客户端 → 服务器
        GMSG	    groupid|sender|content	            服务器 → 客户端
        GCHATFAIL	reason	               服务器 → 客户端
        GOFF	    groupid|sender|content|time	            服务器 → 客户端
        OFFMSG	    sender|content|time	            服务器 → 客户端
        CHATOFFLINE	receiver	               服务器 → 客户端
        HISTORY	    无字段	                客户端 → 服务器
        HISTORY_RESULT	sender|receiver|content|time	服务器 → 客户端
        HISTORY_END	无字段	服务器 → 客户端
        MAKEGROUP	groupname|member,...	客户端 → 服务器
        GROUPOK	groupid|groupname	服务器 → 客户端
        GROUPFAIL	reason	服务器 → 客户端
        GROUPS	groupid:groupname,...	服务器 → 客户端
        BYE	无字段	双向
        SETNICK	nickname	客户端 → 服务器
        NICKOK	nickname	服务器 → 客户端
        NICKFAIL	reason	服务器 → 客户端
     */
    // 常量
    public static final String LOGIN = "login";
    public static final String LOGOK = "logok";
    public static final String LOGFAIL = "logfail";
    public static final String USERS = "users";
    public static final String CHAT = "chat";
    public static final String CHATFAIL = "chatfail";
    public static final String MSG = "msg";
    public static final String GCHAT = "gchat";
    public static final String GMSG = "gmsg";
    public static final String GCHATFAIL = "gchatfail";
    public static final String GOFF = "goff";
    public static final String OFFMSG = "offmsg";
    public static final String CHATOFFLINE = "chatoffline";
    public static final String HISTORY = "history";
    public static final String HISTORYRESULT = "historyresult";
    public static final String HISTORYEND = "historyend";
    public static final String GROUP="GROUP";
    public static final String BYE = "bye";
    public static final String SETNICK = "setnick";
    public static final String NICKOK = "nickok";
    public static final String NICKFAIL = "nickfail";
    public static final String MAKEGROUP = "makegroup";
    public static final String GROUPOK = "groupok";
    public static final String GROUPFAIL = "groupfail";
    public static final String GROUPS = "groups";
    
    public static final String GROUP_PREFIX = "GROUP:";
    public static final String DELIMITER = "|";
    //项分隔符
    public static final String ITEM_DELIMITER = ",";
    //字段内分隔符
    public static final String FIELD_DELIMITER = ":";

    public static final String ENDLINE = "\n";

    public record Message(String sender, String receiver, String content,long time,int delivered) {}

    // 编码方法 ,将消息类型和字段拼接成字符串，不包括ENDLINE
    public static String encode(String type, String... fields) {
        StringBuilder sb = new StringBuilder();
        sb.append(type);
        for (String field : fields) {
            sb.append(DELIMITER).append(field);
        }
        return sb.toString();
    }
    // 解码方法 ,将字符串按DELIMITER分隔，返回字符串数组，[0]为消息类型，后续为字段
    public static String[] decode(String msg) {
        return msg.split(Pattern.quote(DELIMITER));
    }


}
