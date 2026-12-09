import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Chat window between the current user and the seller of a listing.
 * Opened by main.java when the buyer clicks "Message Seller".
 *
 * Flow:
 *   1. On open: GET /api/conversations -> look for an existing chat for this listing.
 *      If found, reuse its id and load history.
 *   2. First send: POST /api/listings/<listingId>/messages (creates convo + sends msg).
 *   3. Later sends: POST /api/conversations/<convoId>/messages.
 *   4. After every send: reload history so timestamps and order are correct.
 */
public class MessageWindow extends JDialog {

    private final int currentUserId;   // who is logged in (the buyer)
    private final int listingID;       // the listing this chat is about

    private int conversationID = -1;   // -1 = we haven't started the chat yet

    private boolean loadingHistory;

    private final JTextArea chatArea = new JTextArea();
    private final JTextField messageField = new JTextField(20);
    private final JButton sendButton = new JButton("Send");
    private final JLabel statusLabel = new JLabel("Ready");

    public MessageWindow(JFrame parent, int currentUserId, int listingID,
                         String sellerName, String itemTitle) {
        this(parent, currentUserId, listingID, sellerName, itemTitle, -1);
    }

    public MessageWindow(JFrame parent, int currentUserId, int listingID,
                         String sellerName, String itemTitle, int conversationId) {
        super(parent, "Chat with " + sellerName + " about " + itemTitle, false);
        this.conversationID = conversationId;
        this.currentUserId = currentUserId;
        this.listingID = listingID;

        setSize(440, 540);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(10, 10));

        // Header
        JLabel header = new JLabel(itemTitle + " - " + sellerName);
        header.putClientProperty("html.disable", true);
        header.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        add(header, BorderLayout.NORTH);

        // Chat history area
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font("SansSerif", Font.PLAIN, 13));
        add(new JScrollPane(chatArea), BorderLayout.CENTER);

        // Bottom: input + status
        JPanel inputRow = new JPanel(new BorderLayout(5, 5));
        inputRow.add(messageField, BorderLayout.CENTER);
        inputRow.add(sendButton, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(inputRow, BorderLayout.NORTH);
        bottom.add(statusLabel, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> sendMessage());
        messageField.addActionListener(e -> sendMessage());

        // On open: try to find an existing conversation for this listing and load it.
        sendButton.setEnabled(false);
        if (conversationID > 0) {
            sendButton.setEnabled(true);
            loadHistory();
        } else findExistingConversation();
        javax.swing.Timer refresh = new javax.swing.Timer(3000, e -> {
            if (isShowing() && sendButton.isEnabled()) loadHistory();
        });
        refresh.start();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) { refresh.stop(); }
        });
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    // -----------------------------------------------------------------
    // STEP 1: look through /api/conversations for one matching this listing
    // -----------------------------------------------------------------
    private void findExistingConversation() {
        statusLabel.setText("Checking for existing chat...");
        new SwingWorker<Integer, Void>() {
            @Override protected Integer doInBackground() throws Exception {
                JsonArray arr = ApiClient.get("/conversations").getAsJsonArray();
                for (JsonElement el : arr) {
                    JsonObject c = el.getAsJsonObject();
                    if (c.get("listing_id").getAsInt() == listingID
                            && c.get("buyer_id").getAsInt() == currentUserId) {
                        return c.get("id").getAsInt();
                    }
                }
                return -1;
            }

            @Override protected void done() {
                try {
                    int id = get();
                    sendButton.setEnabled(true);
                    if (id > 0) {
                        conversationID = id;
                        loadHistory();
                    } else {
                        chatArea.setText("Send a message to start the conversation.\n");
                        statusLabel.setText("New conversation.");
                    }
                } catch (Exception ex) {
                    statusLabel.setText(ApiClient.errorMessage(ex));
                    sendButton.setEnabled(true);
                }
            }
        }.execute();
    }

    // -----------------------------------------------------------------
    // STEP 2: load history for the current conversation
    // -----------------------------------------------------------------
    private void loadHistory() {
        if (conversationID < 0 || loadingHistory) return;
        loadingHistory = true;
        int conversationId = conversationID;

        new SwingWorker<List<Msg>, Void>() {
            @Override protected List<Msg> doInBackground() throws Exception {
                JsonArray arr = ApiClient.get("/conversations/" + conversationId + "/messages")
                        .getAsJsonArray();
                List<Msg> out = new ArrayList<>();
                for (JsonElement el : arr) {
                    JsonObject m = el.getAsJsonObject();
                    out.add(new Msg(
                            m.get("sender_id").getAsInt(),
                            m.has("sender_name") && !m.get("sender_name").isJsonNull()
                                    ? m.get("sender_name").getAsString() : "User",
                            m.get("body").getAsString(),
                            m.has("sent_at") && !m.get("sent_at").isJsonNull()
                                    ? m.get("sent_at").getAsString() : ""
                    ));
                }
                return out;
            }

            @Override protected void done() {
                try {
                    List<Msg> msgs = get();
                    chatArea.setText("");
                    if (msgs.isEmpty()) {
                        chatArea.append("(No messages yet)\n");
                    } else {
                        for (Msg m : msgs) {
                            String who = (m.senderId == currentUserId) ? "You" : m.senderName;
                            chatArea.append(who + "  [" + m.sentAt + "]\n");
                            chatArea.append("  " + m.body + "\n\n");
                        }
                    }
                    chatArea.setCaretPosition(chatArea.getDocument().getLength());
                    if (sendButton.isEnabled()) statusLabel.setText(msgs.size() + " message(s).");
                } catch (Exception ex) {
                    if (sendButton.isEnabled()) statusLabel.setText(ApiClient.errorMessage(ex));
                } finally {
                    loadingHistory = false;
                }
            }
        }.execute();
    }

    // -----------------------------------------------------------------
    // STEP 3: send. Uses /listings/.../messages first time,
    //         /conversations/.../messages after that.
    // -----------------------------------------------------------------
    private void sendMessage() {
        String text = messageField.getText().trim();
        if (text.isEmpty() || !sendButton.isEnabled()) return;

        sendButton.setEnabled(false);
        statusLabel.setText("Sending...");

        final int convoAtStart = conversationID;

        new SwingWorker<Integer, Void>() {
            @Override protected Integer doInBackground() throws Exception {
                JsonObject data = new JsonObject();
                data.addProperty("body", text);

                String path = convoAtStart < 0
                        ? "/listings/" + listingID + "/messages"
                        : "/conversations/" + convoAtStart + "/messages";
                JsonObject out = ApiClient.request("POST", path, data, 201).getAsJsonObject();
                if (convoAtStart < 0)
                    return out.get("conversation_id").getAsInt();
                return convoAtStart;
            }

            @Override protected void done() {
                try {
                    conversationID = get();
                    if (messageField.getText().trim().equals(text)) messageField.setText("");
                    loadHistory();
                } catch (Exception ex) {
                    statusLabel.setText("Send failed.");
                    JOptionPane.showMessageDialog(MessageWindow.this,
                            "Could not send:\n" + ApiClient.errorMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    sendButton.setEnabled(true);
                }
            }
        }.execute();
    }

    // DTO for history worker
    private static class Msg {
        final int senderId;
        final String senderName, body, sentAt;
        Msg(int senderId, String senderName, String body, String sentAt) {
            this.senderId = senderId;
            this.senderName = senderName;
            this.body = body;
            this.sentAt = sentAt;
        }
    }
}