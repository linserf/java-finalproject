package talk.client;

import java.net.Socket;
import talk.common.Common;
import java.io.IOException;
import java.io.BufferedWriter;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.collections.FXCollections;
import java.util.regex.Pattern;
import javafx.application.Application;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.scene.control.TextField;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.geometry.Pos;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.HashMap;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextInputDialog;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.List;
import java.util.ArrayList;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonType;
import javafx.scene.control.SelectionMode;
import java.util.LinkedHashSet;
import java.util.HashSet;


record Session(Socket socket, BufferedReader reader,BufferedWriter writer, String username) {}

class LoginRejectedException extends Exception {
    public LoginRejectedException(String message) {
        super(message);
    }
}

public class Client extends Application {
    Session session;
    private Stage stage;
    Map<String,String> nameMap = new HashMap<>();
    Map<String,String> groupMap = new HashMap<>();
    Map<String,List<String>> chatMap = new HashMap<>();
    Map<String,Integer> unreadMap = new HashMap<>();
    final AtomicReference<String> currentConv = new AtomicReference<>();
    ListView<String> chatList = new ListView<>();
    
    public static void main(String[] args) {
        launch(args);
    }

    public static String getUkey(String username) {
        return "u:" + username;
    }
    public static String getGkey(String groupname) {
        return "g:" + groupname;
    }
    void ensureConversation(String key, String title, boolean activate) {
        chatMap.computeIfAbsent(key, k -> new ArrayList<>());
        unreadMap.putIfAbsent(key, 0);
        if (!chatList.getItems().contains(key)) chatList.getItems().add(key);
        if (activate && currentConv.get() == null) {
            currentConv.set(key);
            chatList.getSelectionModel().select(key);
        }
    }

    String getNickname(String user) {
        String nick = nameMap.get(user);
        return nick == null || nick.isEmpty() ? user : nick + "(" + user + ")";
    }

    @Override
    public void start(Stage stage) throws Exception {
        this.stage = stage;
        // 登录界面
        stage.setScene(buildLoginScene());
        stage.setTitle("登录");
        stage.show();
        stage.setOnCloseRequest(e -> {
            try {
                if(session == null) {
                    return;
                }
                session.writer().write(Common.encode(Common.BYE) + Common.ENDLINE);
                session.writer().flush();
                session.socket().close();
            } catch (IOException ignored) { }
         Platform.exit();
        });
    }
    private void showMainScene() {
        stage.setScene(buildMainScene(session));
        stage.setTitle("多用户即时通信");
        stage.show();
    }

    // 登录界面
    private Scene buildLoginScene() {
        Label usernameLabel = new Label("用户名:");
        Label passwordLabel = new Label("密码:");
        TextField userField = new TextField();
        PasswordField passField = new PasswordField();
        Button loginButton = new Button("登录");
        Label statusLabel = new Label("");
        VBox root = new VBox(10); 
        root.setAlignment(Pos.CENTER);         // 整体居中
        root.getChildren().addAll(
        new Label("多用户即时通信"),
        usernameLabel,
        userField, 
        passwordLabel,
        passField,                          
        loginButton,
        statusLabel
        );
        root.setFillWidth(false);
        Scene scene = new Scene(root, 400, 300);

        // 登录按钮点击事件
        loginButton.setOnAction(e -> {
            String username = userField.getText();
            String password = passField.getText();
            if(username.isEmpty() || password.isEmpty()) {
                statusLabel.setText("请输入用户名和密码");
                return;
            }
            LoginTask task = new LoginTask("localhost", 8888, username, password);

            task.setOnSucceeded(ex -> {          // ← 已在 FX 线程，不用 runLater
                Session session = task.getValue();
                this.session = session;
                showMainScene();
            });

            task.setOnFailed(ex -> {             // ← 也在 FX 线程
                statusLabel.setText("登录失败：" + task.getException().getMessage());
                loginButton.setDisable(false);
            });

            loginButton.setDisable(true);       // 防重复点击
            new Thread(task).start();
        });     
        return scene;
    }
    // 主界面
    private Scene buildMainScene(Session session) {
        Button historyButton = new Button("历史记录");
        Button setNicknameButton = new Button("设置昵称");
        ListView<String> userList = new ListView<>();
        HBox listBox = new HBox(10,userList,chatList);
        TextArea messageArea = new TextArea();
        Button createGroupButton = new Button("创建群聊");
        messageArea.setEditable(false);
        Button sendButton = new Button("发送");
        Label receiverLabel = new Label("新会话（账号）：");
        TextField receiverField = new TextField();
        TextField textField = new TextField();
        HBox inputBar = new HBox(10, receiverLabel, receiverField, textField, sendButton);
        inputBar.setAlignment(Pos.CENTER);
        BorderPane root = new BorderPane();

        HBox top = new HBox(10, new Label("我：" + session.username()), historyButton, setNicknameButton,createGroupButton);
        root.setTop(top);

        root.setLeft(listBox);                // ListView<String> 在线用户
        root.setCenter(messageArea);           // TextArea 消息区
        root.setBottom(inputBar);           // HBox：TextField + 发送 Button
        Scene scene = new Scene(root, 800, 600);
        ReceiveThread messageThread = new ReceiveThread(session, userList, messageArea, sendButton, textField, historyButton, nameMap, groupMap, chatMap, currentConv,chatList,unreadMap,this);
        messageThread.start();
        // 发送按钮点击事件
        sendButton.setOnAction(e -> {
            String typed = receiverField.getText().trim();
            if (!typed.isEmpty()) {
                String key = "u:" + typed;
                ensureConversation(key, typed, false);          // 只建不抢视图
                chatList.getSelectionModel().select(key);       // 触发监听器切过去
                receiverField.clear();
            }
            SendMessageThread sendMessageThread = new SendMessageThread(session, textField, messageArea, currentConv, chatMap);
            sendMessageThread.start();
        });
        // 历史记录按钮点击事件
        historyButton.setOnAction(e -> {
            HistoryThread historyThread = new HistoryThread(session);
            historyThread.start();
        });
        userList.setCellFactory(lv -> new ListCell<String>() {
            @Override
            protected void updateItem(String user, boolean empty) {
                super.updateItem(user, empty);
                if (empty || user == null) {
                    setText(null);
                    return;
                }
                String nick = nameMap.get(user);
                setText(nick == null || nick.isEmpty() ? user : nick + "(" + user + ")");
            }
        });
        chatList.setCellFactory(lv -> new ListCell<String>() {
            @Override
            protected void updateItem(String key, boolean empty) {
                super.updateItem(key, empty);
                if (empty || key == null) {
                    setText(null);
                    return;
                }
                if(key.startsWith("u")) {
                    String user = key.substring(2);
                    String nick = nameMap.get(user);
                    if(unreadMap.get(key).equals(0)) {
                        setText(nick == null || nick.isEmpty() ? user : nick + "(" + user + ")");
                    } else {
                        setText(nick == null || nick.isEmpty() ? user : nick + "(" + user + ")" + "("+String.valueOf(unreadMap.getOrDefault(key, 0)) + ")");
                    }
                } else {
                    String groupid = key.substring(2);
                    String name = groupMap.get(groupid);
                    if(unreadMap.get(key).equals(0)) {
                        setText(name == null || name.isEmpty() ? "群"+groupid : name );
                    } else {
                        setText(name == null || name.isEmpty() ? "群"+groupid : name + "(" + String.valueOf(unreadMap.getOrDefault(key, 0)) + ")" );
                    }
                }

                
            }
        });
        // 设置昵称按钮点击事件
        setNicknameButton.setOnAction(e -> {
            TextInputDialog dialog = new TextInputDialog("");
            dialog.setTitle("修改昵称");
            dialog.setHeaderText("请输入新的昵称");
            dialog.setContentText("昵称：");

            Optional<String> result = dialog.showAndWait();   // 模态，用户关掉才返回
            if (result.isEmpty()) {                            // 点了取消/关闭
                return;
            }
            String nick = result.get().trim();                 // 后面所有判断都用这个 trim 后的值
            if (nick.isEmpty()) {
                return;                                        // 空输入不发报文
            }
            SetNicknameThread setNicknameThread = new SetNicknameThread(session, nick);
            setNicknameThread.start();
        });
        // 创建群聊按钮点击事件
        createGroupButton.setOnAction(e -> {
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("建群");

            TextField nameField = new TextField();
            ListView<String> memberList = new ListView<>();
            memberList.setItems(FXCollections.observableArrayList(userList.getItems()));
            memberList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

            VBox vbox = new VBox(10,
                    new Label("群名："), nameField,
                    new Label("选择成员（按住 Ctrl 多选）："), memberList);
            dialog.getDialogPane().setContent(vbox);
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

            Optional<ButtonType> result = dialog.showAndWait();
            if (result.isEmpty() || result.get() != ButtonType.OK) {
                return;                                  // 取消
            }
            String groupName = nameField.getText().trim();
            if(groupName.isEmpty()) {
                messageArea.appendText("群名不能为空\n");
                return;
            }
            List<String> selectedMembers = memberList.getSelectionModel().getSelectedItems();
            if(selectedMembers.isEmpty()) {
                return;                                        // 空输入不发报文
            }
            CreateGroupThread createGroupThread = new CreateGroupThread(session, groupName, selectedMembers);
            createGroupThread.start();
            
        });
        // 选择聊天记录事件
        chatList.getSelectionModel().selectedItemProperty().addListener((obs, oldKey, newKey) -> {
            if (newKey == null) return;
            currentConv.set(newKey);
            unreadMap.put(newKey, 0);
            chatList.refresh();
            messageArea.clear();
            List<String> lines = chatMap.get(newKey);
            if (lines != null) {
                for (String line : lines) messageArea.appendText(line + "\n");
            }
        });
        // 选择会话事件
        userList.getSelectionModel().selectedItemProperty().addListener((obs, oldKey, newKey) -> {
            if (newKey == null) return;
            ensureConversation("u:"+newKey, newKey, true);
            chatList.getSelectionModel().select("u:"+newKey);
            chatList.refresh();
            
            
        });
        return scene;
    }
}


// 登录任务
class LoginTask extends Task<Session> {
    private final String host, user, pass;
    private final int port;

    public LoginTask(String host, int port, String user, String pass){
        this.host = host;
        this.port = port;
        this.user = user;
        this.pass = pass;
    }

    @Override
    protected Session call() throws Exception {
        try{
            Socket socket = new Socket(host, port);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer.write(Common.encode(Common.LOGIN, user, pass)+Common.ENDLINE);
            writer.flush();
            String line = reader.readLine();
            System.out.println(line);
            String[] fields = Common.decode(line);
            if(fields[0].equals(Common.LOGFAIL)) {
                socket.close();
                reader.close();
                writer.close();
                throw new LoginRejectedException(fields[1]);
            }
            return new Session(socket, reader, writer, user);

        } catch(LoginRejectedException e) {
            throw e;
        } catch(IOException e) {
            throw new IOException("无法连接服务器");
        }
    }
}

// 接收线程
class ReceiveThread extends Thread {
    private final Session session;
    private final ListView<String> userList;
    private final TextArea messageArea;
    private final Button sendButton;
    private final TextField inputField;
    private final Button historyButton;
    private final Map<String,String> nameMap;
    private final Map<String,String> groupMap;
    private final Map<String,List<String>> chatMap;
    private final AtomicReference<String> currentConv;
    private ListView<String> chatList;
    private final Map<String,Integer> unreadMap;
    private final Client owner;

    public ReceiveThread(Session session, ListView<String> userList, TextArea messageArea, Button sendButton, TextField inputField, Button historyButton, Map<String,String> nameMap, Map<String,String> groupMap, Map<String,List<String>> chatMap, AtomicReference<String> currentConv, ListView<String> chatList, Map<String,Integer> unreadMap,Client owner){
        this.session = session;
        this.userList = userList;
        this.messageArea = messageArea;        
        this.sendButton = sendButton;
        this.inputField = inputField;
        this.historyButton = historyButton;
        this.nameMap = nameMap;
        this.groupMap = groupMap;
        this.chatMap = chatMap;
        this.currentConv = currentConv;
        this.chatList = chatList;
        this.unreadMap = unreadMap;
        this.owner = owner ;
    }




    @Override
    synchronized public void run() {
        while(true) {
                try{
                    String line = session.reader().readLine();
                    if(line.isEmpty()) {
                        break;
                    }
                System.out.println(line);
                String[] fields = Common.decode(line);
                if(fields[0].equals(Common.USERS)) {
                    String[] userlines = fields[1].split(Pattern.quote(","));
                    String[] name = new String[userlines.length];
                    int i = 0;
                    for(String userline : userlines) {
                        name[i++] = userline.split(Common.FIELD_DELIMITER)[0];
                    }
                    
                    Platform.runLater(() -> userList.setItems(FXCollections.observableArrayList(name)));
                    for(String userline : userlines) {
                        Platform.runLater(() -> nameMap.put(userline.split(Common.FIELD_DELIMITER)[0], userline.split(Common.FIELD_DELIMITER)[1]));
                        Platform.runLater(() -> userList.refresh());
                    }
                    continue;
                }
                if(fields[0].equals(Common.MSG)) {
                    String key = Client.getUkey(fields[1]);
                    String text = owner.getNickname(fields[1]) + ":"+fields[2];
                    Platform.runLater(() -> { owner.ensureConversation(key, owner.getNickname(fields[1]), true);chatMap.get(key).add(text); if (key.equals(currentConv.get())) messageArea.appendText(text + "\n");if(!key.equals(currentConv.get())) unreadMap.merge(key, 1, Integer::sum);chatList.refresh();});
                    continue;
                }
                if(fields[0].equals(Common.CHATFAIL)) {
                    Platform.runLater(() -> messageArea.appendText("聊天失败：" + fields[1] + "\n"));
                    continue;
                }
                if(fields[0].equals(Common.HISTORYRESULT)) {
                    LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(fields[4])), ZoneId.systemDefault());
                    String time = dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                    String text;
                    String key;
                    if(fields[2].startsWith(Common.GROUP_PREFIX)){
                        key = Client.getGkey(fields[2].substring(Common.GROUP_PREFIX.length()));
                        text = "群消息："+owner.getNickname(fields[1]) + ":"+fields[3]+"，时间："+time;
                    }else{
                        String me = session.username();
                        String other = fields[1].equals(me) ? fields[2] : fields[1];
                        key = Client.getUkey(other);
                        text = owner.getNickname(fields[1]) + ":" + fields[3] + "，时间：" + time;  
                    }
                    owner.ensureConversation(key, owner.getNickname(fields[1]), false);
                    Platform.runLater(() -> chatMap.get(key).add(text));
                    if(key.equals(currentConv.get())){
                        Platform.runLater(() -> messageArea.appendText(text + "\n"));
                    }
                    continue;
                }
                if(fields[0].equals(Common.HISTORYEND)) {
                    Platform.runLater(() -> chatList.refresh());
                    continue;
                }
                if(fields[0].equals(Common.GMSG)) {
                    String key = Client.getGkey(fields[1]);
                    String text = "群消息："+owner.getNickname(fields[2]) + ":"+fields[3];
                    String  group = groupMap.get(fields[1]);
                    if(group == null || group.isEmpty()){
                        group = "群"+fields[1];
                    }
                    String finalGroup = group;
                    groupMap.put(fields[1], group);
                    Platform.runLater(() -> { owner.ensureConversation(key, finalGroup, true);chatMap.get(key).add(text); if (key.equals(currentConv.get())) messageArea.appendText(text + "\n");if(!key.equals(currentConv.get())) unreadMap.merge(key, 1, Integer::sum);chatList.refresh();});
                    continue;
                }
                if(fields[0].equals(Common.GCHATFAIL)) {
                    Platform.runLater(() -> messageArea.appendText("群消息失败：" + fields[1] + "\n"));
                    continue;
                }
                if(fields[0].equals(Common.OFFMSG)) {
                    String key = Client.getUkey(fields[1]);
                    LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(fields[3])), ZoneId.systemDefault());
                    String time = dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                    String text = "离线私聊消息 "+owner.getNickname(fields[1]) + ":" + fields[2]+" ("+time+")";
                    Platform.runLater(() -> { owner.ensureConversation(key, owner.getNickname(fields[1]), true);chatMap.get(key).add(text); if (key.equals(currentConv.get())) messageArea.appendText(text + "\n");if(!key.equals(currentConv.get())) unreadMap.merge(key, 1, Integer::sum);chatList.refresh();});
                    continue;
                }
                if (fields[0].equals(Common.GOFF)) {
                    String key = Client.getGkey(fields[1]);                 // 群 id
                    LocalDateTime dt = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(Long.parseLong(fields[4])), ZoneId.systemDefault());
                    String time = dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                    String text = "离线群消息 " + owner.getNickname(fields[2]) + ":" + fields[3] + " (" + time + ")";
                    String group = groupMap.get(key);
                    if(group == null || group.isEmpty()){
                        group = "群"+fields[1];
                    }
                    String finalGroup = group;
                    groupMap.put(key, group);
                    Platform.runLater(() -> { owner.ensureConversation(key, finalGroup, true);chatMap.get(key).add(text); if (key.equals(currentConv.get())) messageArea.appendText(text + "\n");if(!key.equals(currentConv.get())) unreadMap.merge(key, 1, Integer::sum);chatList.refresh();});
                    continue;
                }
                if(fields[0].equals(Common.CHATOFFLINE)) {
                    Platform.runLater(() -> messageArea.appendText(owner.getNickname(fields[1])+"离线，消息已保存\n"));
                    continue;
                }
                if(fields[0].equals(Common.NICKOK)) {
                    Platform.runLater(() -> messageArea.appendText("昵称修改成功\n"));
                    continue;
                }
                if(fields[0].equals(Common.NICKFAIL)) {
                    Platform.runLater(() -> messageArea.appendText("昵称修改失败：" + fields[1] + "\n"));
                    continue;
                }
                if(fields[0].equals(Common.GROUPOK)) {
                    Platform.runLater(() -> groupMap.put(fields[1], fields[2]));
                    Platform.runLater(() -> owner.ensureConversation("g:"+fields[1], fields[2], true));
                    Platform.runLater(() -> chatList.refresh());
                    continue;
                }
                if(fields[0].equals(Common.GROUPFAIL)) {
                    Platform.runLater(() -> messageArea.appendText("创建群失败：" + fields[1] + "\n"));
                    continue;
                }
                if(fields[0].equals(Common.GROUPS)) {
                    Platform.runLater(() -> groupMap.clear());
                    if(fields.length == 1){
                        continue;
                    }
                    String[] groupLines = fields[1].split(Common.ITEM_DELIMITER);
                    ArrayList<String> groupNames = new ArrayList<>();
                    ArrayList<String> groupids = new ArrayList<>();
                    for(String groupline : groupLines) {
                        groupids.add(groupline.split(Common.FIELD_DELIMITER)[0]);
                        groupNames.add(groupline.split(Common.FIELD_DELIMITER)[1]);
                    }
                    for(int i = 0; i < groupNames.size(); i++) {
                        final int finalI = i;
                        Platform.runLater(() -> groupMap.put(groupids.get(finalI), groupNames.get(finalI)));
                        Platform.runLater(() -> chatList.refresh());
                        Platform.runLater(() -> owner.ensureConversation(Client.getGkey(groupids.get(finalI)), groupNames.get(finalI), false));
                        Platform.runLater(() -> chatList.refresh());
                    }
                    continue;
                }
            } catch(IOException e) {
                onDisconnected();
                e.printStackTrace();
                break;
            }

        }
        onDisconnected();
    }
    private void onDisconnected() {
        Platform.runLater(() -> {
            messageArea.appendText("与服务器断开连接\n");
            sendButton.setDisable(true);
            historyButton.setDisable(true);
            inputField.setDisable(true);
        });
    try { session.socket().close(); } catch (IOException ignored) { }
    }
}



// 发送线程
class SendMessageThread extends Thread {
    private final Session session;
    private final TextField inputField;
    private final TextArea messageArea;
    private final AtomicReference<String> currentConv;
    private final Map<String,List<String>> chatMap;


    public SendMessageThread(Session session, TextField inputField, TextArea messageArea, AtomicReference<String> currentConv, Map<String,List<String>> chatMap){
        this.session = session;
        this.inputField = inputField;
        this.messageArea = messageArea;
        this.currentConv = currentConv;
        this.chatMap = chatMap;
    }
    @Override
    synchronized public void run() {
         try{
            if(currentConv.get() == null) {
                Platform.runLater(() -> messageArea.appendText("请先选择一个会话\n"));
                return;
            }
            if(inputField.getText().isEmpty()) {
                return;
            }
            if(currentConv.get().startsWith("u")) {
                String message = inputField.getText();
                session.writer().write(Common.encode(Common.CHAT, currentConv.get().substring(2), message)+Common.ENDLINE);
                session.writer().flush();
                Platform.runLater(() -> {messageArea.appendText("我：" + message + "\n");chatMap.computeIfAbsent(currentConv.get(), k -> new ArrayList<>()).add("我：" + message);});
                Platform.runLater(() -> inputField.setText(""));
            }else {
                String message = inputField.getText();
                session.writer().write(Common.encode(Common.GCHAT, currentConv.get().substring(2), message)+Common.ENDLINE);
                session.writer().flush();
                Platform.runLater(() -> {messageArea.appendText("我：" + message + "\n");chatMap.computeIfAbsent(currentConv.get(), k -> new ArrayList<>()).add("我：" + message);});
                Platform.runLater(() -> inputField.setText(""));
            }
        } catch(IOException e) {
            e.printStackTrace();
        }
    }
}

// 历史记录线程
class HistoryThread extends Thread {
    private final Session session;
    

    public HistoryThread(Session session){
        this.session = session;
    }
    @Override
    synchronized public void run() {
        try{
            session.writer().write(Common.encode(Common.HISTORY, "")+Common.ENDLINE);
            session.writer().flush();
        } catch(IOException e) {
            e.printStackTrace();
        }
    }
}


class SetNicknameThread extends Thread {
    private final Session session;
    private final String nickname;

    public SetNicknameThread(Session session, String nickname){
        this.session = session;
        this.nickname = nickname;
    }
    @Override
    synchronized public void run() {
        try{
            session.writer().write(Common.encode(Common.SETNICK, nickname)+Common.ENDLINE);
            session.writer().flush();
        } catch(IOException e) {
            e.printStackTrace();
        }
    }
}

class CreateGroupThread extends Thread {
    private final Session session;
    private final String groupName;
    private final HashSet<String> memberList;


    public CreateGroupThread(Session session, String groupName, List<String> memberList){
        this.session = session;
        this.groupName = groupName;
        this.memberList = new LinkedHashSet<>(memberList);

    }
    @Override
    synchronized public void run() {
        if(groupName.isEmpty()) {
            return;
        }
        memberList.add(session.username());
        try{
            String memberStr = String.join(Common.ITEM_DELIMITER, memberList);
            session.writer().write(Common.encode(Common.MAKEGROUP, groupName, memberStr)+Common.ENDLINE);
            session.writer().flush();
        } catch(IOException e) {
            e.printStackTrace();
        }
    }
}