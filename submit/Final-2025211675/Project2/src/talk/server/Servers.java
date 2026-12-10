package talk.server;

import java.net.ServerSocket;
import java.net.Socket;
import java.io.*;
import talk.common.Common;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import talk.db.Db;
import talk.common.Common.Message;
import java.util.LinkedHashSet;
import java.util.HashSet;


enum ChatStatus {
    ONLINE,
    OFFLINE,
    NOT_FOUND
}

public class Servers {
    private static final int PORT = 8888 ;
    private static final Map<String, Connect> writers = new HashMap<>();
    public static void main(String[] args) {
        // 初始化数据库
        Db db = new Db();
        db.init();
        // 启动服务器，等待客户端连接
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                // 等待客户端连接
                Socket socket = serverSocket.accept();
                // 创建客户端处理线程
                new ClientHandler(socket, writers, db).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}

class ClientHandler extends Thread {
    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;
    private String username = null;
    private Map<String, Connect> writers;
    private Connect self;
    private Db db;

    public ClientHandler(Socket socket, Map<String, Connect> writers, Db db) {
        this.socket = socket;
        try {
            this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
            this.writers = writers;
            this.db = db;
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    // 广播用户列表
    private void broadcastUsers(Map<String, Connect> writers) {
        List<Connect> targets;
        ArrayList<String> userlines = new ArrayList<>();
        synchronized (writers) {
            targets = new ArrayList<>(writers.values());
            for (Connect c : targets) {
                if(c.nickname == null || c.nickname.equals("")){
                    userlines.add(c.username + Common.FIELD_DELIMITER + c.username);
                }else{
                    userlines.add(c.username + Common.FIELD_DELIMITER + c.nickname);
                }
            }
        }
        String userline = Common.encode(Common.USERS, String.join(Common.ITEM_DELIMITER, userlines));
        for (Connect c : targets) {
            try {
                c.send(userline);
            } catch (IOException e) {
                // 这个连接已经死了。记一行日志，继续发给下一个。
                System.err.println("Failed to send USERS update to " + c.username);
            }
        }
    }

    private void sendGroups(String username, Connect self) {
        ArrayList<String> groupnames = new ArrayList<>();
        ArrayList<String> groupids = new ArrayList<>();
        groupids = new ArrayList<>(db.groupsOf(username));
        for (String group : groupids) {
            String groupname = db.groupName(group);
            if(groupname != null){
                groupnames.add(groupname);
            }else{
                groupnames.add("");
            }
        }
        ArrayList<String> grouplines = new ArrayList<>();
        for (int i = 0; i < groupnames.size(); i++) {
            grouplines.add(groupids.get(i)+Common.FIELD_DELIMITER+groupnames.get(i));
        }
        try {
            self.send(Common.GROUPS, String.join(Common.ITEM_DELIMITER, grouplines));
        } catch (IOException e) {
            System.err.println("Failed to send GROUPS update to " + self.username);
        }
        
    }

    @Override
    public void run() {
        boolean loggedIn = false; // 登录状态
        try {
            String loginMessage = reader.readLine(); // 读取登录消息
            if (loginMessage == null) {
                socket.close();
                return;
            }

            String[] parts = Common.decode(loginMessage); // 解码登录消息
            // 检查登录消息是否有效
                if (parts.length < 3 || !Common.LOGIN.equals(parts[0])||parts.length > 3) {
                writer.write(Common.encode(Common.LOGFAIL, "无效登录消息"));
                writer.flush();
                socket.close();
                return;
            }
            username = parts[1];
            String password = parts[2];

            
            boolean ok = false;
            String reason = null;
            synchronized (writers) {
                //若用户已经登录，拒绝这一次登录
                if (writers.containsKey(username)) {
                    reason = "用户已登录，不能重复登录";
                //若用户名或密码错误，拒绝这一次登录
                } else if (!db.verifyLogin(username, password)) {
                    reason = "用户名或密码错误";
                //若用户名或密码正确，登录成功
                } else {
                    ok = true;
                    writers.put(username, new Connect(socket, username, db.getNickname(username), writer, reader));
                    loggedIn = true;
                    self = writers.get(username);
                }
            }
            if (ok) {
                // 登录成功，回报登录成功消息
                self.send(Common.LOGOK, username);
                //广播用户列表
                broadcastUsers(writers);
                //广播群列表
                sendGroups(username, self);
                System.out.println("User " + username + " logged in successfully.");
                List<Message> undelivered = new ArrayList<>();
                List<Message> groupUndelivered = new ArrayList<>();
                // 从数据库中获取未发送的消息
                synchronized (db) {
                    undelivered = db.fetchUndelivered(username);
                }
                long lastLoginTime = 0;
                // 从数据库中获取用户上次登录时间
                synchronized (db) {
                    lastLoginTime = db.getLastLoginTime(username);
                }
                // 从数据库中获取用户离线消息
                synchronized (db) {
                    groupUndelivered = db.getMessagesAfter(username, lastLoginTime);
                }
                // 发送未发送的消息
                for (Message msg : undelivered) {
                    try {
                        self.send(Common.OFFMSG,msg.sender(), msg.content(), String.valueOf(msg.time()));
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
                for (Message msg : groupUndelivered) {
                    try {
                        if(lastLoginTime != 0){
                            self.send(Common.GOFF,msg.receiver().split(Common.FIELD_DELIMITER)[1],msg.sender(),msg.content(), String.valueOf(msg.time()));
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
                // 从数据库中更新用户上次登录时间
                synchronized (db) {
                    db.updateLastLoginTime(username, System.currentTimeMillis());
                }
                // 清空未发送的消息
                // 用户已进入 writers，不会再走离线分支
                synchronized (db) {
                    if(!undelivered.isEmpty()){
                        db.markDelivered(username);
                    }
                }
                // 处理客户端消息
                while (true) {
                    String line = reader.readLine();
                    if (line == null) {
                        break;
                    }
                    String[] msg = Common.decode(line);
                    if (msg[0].equals(Common.BYE)) {
                        break;//客户端请求退出，跳出循环
                    }else if (msg[0].equals(Common.CHAT)) {
                        // 处理聊天消息
                        // 检查消息是否有效
                        if (msg.length < 3) {
                            self.send(Common.CHATFAIL, "无效聊天消息");
                            continue;
                        }
                        String receiver = msg[1];
                        String content = msg[2];
                        Connect target = null;
                        ChatStatus status = ChatStatus.ONLINE;
                        synchronized (writers) {
                            target = writers.get(receiver);
                            if (target == null) {
                                //若接收者不在线，插入消息到数据库
                                if (db.exists(receiver)) {
                                    db.insert(username, receiver, content, System.currentTimeMillis(), 0);
                                    status = ChatStatus.OFFLINE;
                                //若接收者不存在，回报错误消息
                                } else {
                                    status = ChatStatus.NOT_FOUND;
                                }
                            //若接收者在线，发送消息消息
                            } else {
                                status = ChatStatus.ONLINE;
                            }
                        }
                        //若接收者在线，发送消息消息
                        if(status == ChatStatus.ONLINE) {
                            target.send(Common.MSG, username, content);
                            // 插入消息到数据库
                            db.insert(username, receiver, content, System.currentTimeMillis());
                            System.out.println(self.username + " Sent message to " + receiver + ": " + content);
                            continue;
                        }
                        //若接收者不在线，回报离线消息
                        if(status == ChatStatus.OFFLINE) {
                            self.send(Common.CHATOFFLINE, receiver);
                            continue;
                        }
                        //若接收者不存在，回报错误消息
                        if(status == ChatStatus.NOT_FOUND) {
                            self.send(Common.CHATFAIL, "接收者不存在");
                            continue;
                        }
                    }else if (msg[0].equals(Common.HISTORY)) {
                        List<Message> list = db.search(username, username);

                        for (Message m : list) {
                            self.send(Common.HISTORYRESULT, m.sender(), m.receiver(), m.content(), String.valueOf(m.time()));
                        }
                        self.send(Common.HISTORYEND);
                    }else if (msg[0].equals(Common.GCHAT)) {
                        if (msg.length < 3) {
                            self.send(Common.GCHATFAIL, "无效群消息");
                            continue;
                        }
                        String groupid = msg[1].trim();
                        String content = msg[2];
                        if(!db.groupsOf(username).contains(groupid)){
                            self.send(Common.GCHATFAIL, "您不是群成员或群不存在");
                            continue;
                        }
                        long time = System.currentTimeMillis();
                        List<String> members = db.membersOf(groupid);
                        List<Connect> targets = new ArrayList<>();
                        synchronized (writers) {
                            for(String member : members){
                                if(member.equals(username)){
                                    continue;
                                }
                                targets.add(writers.get(member));
                            }
                        }
                        for(Connect target : targets){
                            if(target != null){
                                target.send(Common.GMSG, groupid, username, content);
                            }
                        }
                        db.insert(username, Common.GROUP_PREFIX+groupid, content, time,1);
                    }else if (msg[0].equals(Common.SETNICK)) {
                        if (msg.length < 2) {
                            self.send(Common.NICKFAIL, "无效昵称");
                            continue;
                        }
                        String nickname = msg[1].trim();
                        if(nickname.isEmpty()){
                            self.send(Common.NICKFAIL, "昵称不能为空");
                            continue;
                        }
                        if(nickname.contains(Common.DELIMITER)||nickname.contains(Common.FIELD_DELIMITER)||nickname.contains(Common.ITEM_DELIMITER)||nickname.length()>16){
                            self.send(Common.NICKFAIL, "昵称包含非法字符或长度超过16个字符");
                            continue;
                        }
                        boolean state;
                        synchronized (db) {
                            state = db.updateNickname(username, nickname);
                        }
                        if(state){
                            synchronized (writers) {
                                self.nickname = nickname;
                            }
                            broadcastUsers(writers);
                            self.send(Common.NICKOK, nickname);
                        }else{
                            self.send(Common.NICKFAIL, "更新昵称失败");
                        }
                    }else if (msg[0].equals(Common.MAKEGROUP)) {
                        if (msg.length < 3) {
                            self.send(Common.GROUPFAIL, "无效创建群参数");
                            continue;
                        }
                        String groupname = msg[1].trim();
                        HashSet<String> members = new LinkedHashSet<>();
                        String[] membersArray = msg[2].split(Common.ITEM_DELIMITER);
                        for (String member : membersArray) {
                            if(!member.isEmpty()){
                                members.add(member);
                            }
                        }
                        if(groupname.isEmpty() || groupname.contains(Common.DELIMITER) || groupname.contains(Common.FIELD_DELIMITER) || groupname.contains(Common.ITEM_DELIMITER)){
                            self.send(Common.GROUPFAIL, "群名包含非法字符");
                            continue;
                        }
                        if(db.groupExists(groupname)){
                            self.send(Common.GROUPFAIL, "群名已存在");
                            continue;
                        }
                        boolean adminexists = false;
                        boolean memberexists = false;
                        for(String member : members){
                            if(!db.exists(member)){
                                self.send(Common.GROUPFAIL, "群成员"+member+"不存在");
                                memberexists = true;
                                continue;
                            }
                            if(member.equals(username)){
                                adminexists = true;
                            }
                        }
                        if(memberexists){
                            continue;
                        }
                        if(!adminexists){
                            self.send(Common.GROUPFAIL, "群主不在成员列表中");
                            continue;
                        }
                        int state;
                        synchronized (db) {
                            state = db.createGroup(groupname,username, new ArrayList<>(members));
                        }
                        if(state>0){
                            self.send(Common.GROUPOK, String.valueOf(state),groupname);
                            List<String> groupnames = db.membersOf(String.valueOf(state));
                            List<Connect> targets = new ArrayList<>();
                            synchronized (writers) {
                                for(String name : groupnames){
                                    targets.add(writers.get(name));
                                }
                            }
                            for(Connect c : targets){
                                if(c != null){
                                    sendGroups(c.username,c);
                                }
                            }
                        }else{
                            self.send(Common.GROUPFAIL, "创建群失败");
                            continue;
                        }


                    }
                    else{
                        System.out.println("Received message from " + username + ": " + line);
                    }
                }
            } else {
                // 登录失败，回报登录失败消息
                // 若登录失败，则关闭当前连接，不处理其他消息
                writer.write(Common.encode(Common.LOGFAIL, reason) + Common.ENDLINE);
                writer.flush();
                socket.close();
                return;
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            // 登录失败或客户端断开连接，移除用户
            try {
                synchronized (writers) {
                    if (loggedIn) {
                        writers.remove(username);
                    }
                }
                if(loggedIn){
                    synchronized (db) {
                        db.updateLastLoginTime(username, System.currentTimeMillis());
                    }
                }
                if(loggedIn) {
                    System.out.println("User " + username + " logged out.");
                    broadcastUsers(writers);
                    String[] names;
                    synchronized (writers) {
                        names = writers.keySet().toArray(new String[0]);
                    }
                    System.out.println("Current online users: " + String.join(", ", names));
                }
                if (reader != null) reader.close();
                if (writer != null) writer.close();
                if (socket != null) socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}
