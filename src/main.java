import com.formdev.flatlaf.FlatLightLaf;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Gson;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class main extends JFrame {

    private static final String API_URL =
            "https://lakehead-students-shop.onrender.com/api/listings";
    private static final String API_BASE =
            "https://lakehead-students-shop.onrender.com/api";

    private final JTextField searchField = new JTextField(22);
    private final JButton searchButton = new JButton("Search");
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton createListingButton = new JButton("Create Listing");
    private final JButton inboxButton = new JButton("Inbox");
    private final JLabel statusLabel = new JLabel("Ready");

    private final int userID;

    private final DefaultTableModel tableModel =
            new DefaultTableModel(
                    new String[]{"Item", "Price", "Category", "Condition", "Seller"}, 0) {
                @Override
                public boolean isCellEditable(int row, int column) { return false; }
            };

    private final JTable table = new JTable(tableModel);
    private List<Listing> displayedListings = new ArrayList<>();

    public main(int userID) {
        super("Lakehead Students Shop");
        this.userID = userID;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 500);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel("Lakehead Students Shop - Browse Listings");
        heading.setFont(new Font("Arial", Font.BOLD, 20));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Find an item:"));
        controls.add(searchField);
        controls.add(searchButton);
        controls.add(refreshButton);
        controls.add(createListingButton);
        controls.add(inboxButton);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        add(top, BorderLayout.NORTH);
        top.add(heading, BorderLayout.NORTH);
        top.add(controls, BorderLayout.SOUTH);

        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        searchButton.addActionListener(e -> loadListings());
        searchField.addActionListener(e -> loadListings());
        refreshButton.addActionListener(e -> {
            searchField.setText("");
            loadListings();
        });
        createListingButton.addActionListener(e -> createListing());
        inboxButton.addActionListener(e -> openInbox());

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.getSelectedRow();
                    if (row >= 0 && row < displayedListings.size()) {
                        showListing(displayedListings.get(row));
                    }
                }
            }
        });

        loadListings();
    }

    private void loadListings() {
        final String searchText = searchField.getText().trim();
        searchButton.setEnabled(false);
        refreshButton.setEnabled(false);
        statusLabel.setText("Loading listings...");

        new SwingWorker<List<Listing>, Void>() {
            @Override
            protected List<Listing> doInBackground() throws Exception {
                String url = API_URL;
                if (!searchText.isEmpty()) {
                    url += "?q=" + URLEncoder.encode(searchText, StandardCharsets.UTF_8);
                }

                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(4))
                        .build();

                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(10))
                        .GET()
                        .build();

                HttpResponse<String> response = client.send(
                        request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() != 200) {
                    throw new IllegalStateException(
                            "Server returned HTTP " + response.statusCode());
                }

                return parseListings(response.body());
            }

            @Override
            protected void done() {
                searchButton.setEnabled(true);
                refreshButton.setEnabled(true);
                try {
                    displayedListings = get();
                    tableModel.setRowCount(0);

                    for (Listing item : displayedListings) {
                        tableModel.addRow(new Object[]{
                                item.title,
                                String.format(Locale.CANADA, "$%.2f", item.priceCents / 100.0),
                                item.category,
                                item.condition.replace('_', ' '),
                                item.seller
                        });
                    }

                    statusLabel.setText(
                            displayedListings.size() +
                                    " listing(s) found. Double-click for details.");

                } catch (Exception ex) {
                    statusLabel.setText(
                            "Could not load listings. Is the Flask server running?");
                    JOptionPane.showMessageDialog(main.this,
                            "Unable to contact the backend.\n\n" +
                                    ex.getMessage() +
                                    "\n\nStart Flask from the project's backend folder.",
                            "Connection problem",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void showListing(Listing item) {
        boolean isOwner = item.sellerID == userID;

        JTextArea details = new JTextArea(
                "Item: " + item.title + "\n" +
                "Price: " + String.format(Locale.CANADA, "$%.2f", item.priceCents / 100.0) + "\n" +
                "Category: " + item.category + "\n" +
                "Condition: " + item.condition.replace('_', ' ') + "\n" +
                "Seller: " + item.seller + "\n\n" +
                "Description:\n" + item.description
        );
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setBackground(UIManager.getColor("Panel.background"));

        Object[] options;
        int choice;

        if (isOwner) {
            options = new Object[]{"Close", "Edit Listing", "Delete Listing"};
            choice = JOptionPane.showOptionDialog(
                    this, details, "Listing details",
                    JOptionPane.YES_NO_CANCEL_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null, options, options[0]);
            if (choice == 1) editListing(item);
            else if (choice == 2) deleteListing(item.id);
        } else {
            options = new Object[]{"Close", "Message Seller"};
            choice = JOptionPane.showOptionDialog(
                    this, details, "Listing details",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null, options, options[0]);
            if (choice == 1) {
                MessageWindow chat = new MessageWindow(this, userID, item.id,
                        item.seller, item.title);
                chat.setVisible(true);
            }
        }
    }

    // ---------------- Inbox: list all conversations for the current user ----------------
    private void openInbox() {
        new SwingWorker<List<Convo>, Void>() {
            @Override protected List<Convo> doInBackground() throws Exception {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(API_BASE + "/conversations"))
                        .GET().build();
                HttpResponse<String> res = ApiClient.client.send(req,
                        HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() != 200)
                    throw new IllegalStateException("HTTP " + res.statusCode());

                JsonArray arr = JsonParser.parseString(res.body()).getAsJsonArray();
                List<Convo> out = new ArrayList<>();
                for (JsonElement el : arr) {
                    JsonObject c = el.getAsJsonObject();
                    out.add(new Convo(
                            c.get("id").getAsInt(),
                            c.get("listing_id").getAsInt(),
                            c.get("listing_title").getAsString(),
                            c.has("last_message") && !c.get("last_message").isJsonNull()
                                    ? c.get("last_message").getAsString() : ""
                    ));
                }
                return out;
            }

            @Override protected void done() {
                try {
                    List<Convo> convos = get();
                    if (convos.isEmpty()) {
                        JOptionPane.showMessageDialog(main.this, "No conversations yet.");
                        return;
                    }
                    String[] choices = new String[convos.size()];
                    for (int i = 0; i < convos.size(); i++) {
                        Convo c = convos.get(i);
                        String preview = c.lastMessage.length() > 40
                                ? c.lastMessage.substring(0, 40) + "..."
                                : c.lastMessage;
                        choices[i] = c.listingTitle + "  —  " + preview;
                    }
                    String pick = (String) JOptionPane.showInputDialog(
                            main.this, "Pick a conversation:", "Inbox",
                            JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]);
                    if (pick == null) return;
                    int idx = java.util.Arrays.asList(choices).indexOf(pick);
                    Convo c = convos.get(idx);
                    new MessageWindow(main.this, userID, c.listingId,
                            "Conversation " + c.id, c.listingTitle, c.id).setVisible(true);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(main.this,
                            "Could not load inbox:\n" + ex.getMessage());
                }
            }
        }.execute();
    }

    private static class Convo {
        final int id, listingId;
        final String listingTitle, lastMessage;
        Convo(int id, int listingId, String listingTitle, String lastMessage) {
            this.id = id; this.listingId = listingId;
            this.listingTitle = listingTitle; this.lastMessage = lastMessage;
        }
    }

    // ---------------- createListing ----------------
    private void createListing() {
        JDialog dialog = new JDialog(this, "Create Listing", true);
        dialog.setSize(450, 450);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        JTextField titleField = new JTextField();
        JTextArea descriptionArea = new JTextArea(4, 20);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        JTextField priceField = new JTextField();
        JComboBox<String> categoryBox = new JComboBox<>(new String[]{
                "Textbooks", "Electronics", "Furniture",
                "School Supplies", "Clothing", "Housing and Sublets", "Other"});
        JComboBox<String> conditionBox = new JComboBox<>(new String[]{
                "New", "Like new", "Used", "Fair"});

        form.add(new JLabel("Item Title"));
        form.add(titleField);
        form.add(new JLabel("Description: "));
        form.add(descriptionArea);
        form.add(new JLabel("Price ($): "));
        form.add(priceField);
        form.add(new JLabel("Category: "));
        form.add(categoryBox);
        form.add(new JLabel("Condition: "));
        form.add(conditionBox);

        JButton submitButton = new JButton("Post Listing");
        submitButton.addActionListener(e -> {
            String title = titleField.getText().trim();
            String description = descriptionArea.getText().trim();
            String priceText = priceField.getText().trim();
            if (title.isEmpty() || priceText.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Please enter a title and price");
                return;
            }
            try {
                double price = Double.parseDouble(priceText);
                if (price < 0) {
                    JOptionPane.showMessageDialog(dialog, "Price cannot be negative");
                    return;
                }
                int categoryID = categoryBox.getSelectedIndex() + 1;
                String condition = conditionBox.getSelectedItem().toString()
                        .toLowerCase().replace(" ", "_");
                postListing(title, description, price, categoryID, condition, dialog);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dialog, "Please enter a valid price.");
            }
        });

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(submitButton, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void postListing(String title, String description, double price,
                             int categoryID, String condition, JDialog dialog) {
        try {
            Gson gson = new Gson();
            JsonObject data = new JsonObject();
            data.addProperty("title", title);
            data.addProperty("description", description);
            data.addProperty("price", price);
            data.addProperty("category_id", categoryID);
            data.addProperty("condition", condition);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://lakehead-students-shop.onrender.com/api/listings"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(data)))
                    .build();
            HttpResponse<String> response = ApiClient.client.send(request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 201) {
                JOptionPane.showMessageDialog(dialog, "Listing created successfully!");
                dialog.dispose();
                loadListings();
            } else {
                JOptionPane.showMessageDialog(dialog,
                        "Could not create listing:\n" + response.body());
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(dialog,
                    "Could not connect to the marketplace server.");
        }
    }

    // ---------------- editListing ----------------
    private void editListing(Listing item) {
        JDialog dialog = new JDialog(this, "Edit Listing", true);
        dialog.setSize(450, 450);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        JTextField titleField = new JTextField(item.title);
        JTextArea descriptionArea = new JTextArea(item.description, 4, 20);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        JTextField priceField = new JTextField(
                String.format("%.2f", item.priceCents / 100.0));

        String[] categories = {"Textbooks", "Electronics", "Furniture",
                "School Supplies", "Clothing", "Housing & Sublets", "Other"};
        JComboBox<String> categoryBox = new JComboBox<>(categories);
        categoryBox.setSelectedItem(item.category);

        String[] conditions = {"New", "Like New", "Used", "Fair"};
        JComboBox<String> conditionBox = new JComboBox<>(conditions);
        conditionBox.setSelectedItem(item.condition.replace('_', ' ')
                .substring(0, 1).toUpperCase()
                + item.condition.replace('_', ' ').substring(1));

        form.add(new JLabel("Title:"));
        form.add(titleField);
        form.add(new JLabel("Description:"));
        form.add(new JScrollPane(descriptionArea));
        form.add(new JLabel("Price:"));
        form.add(priceField);
        form.add(new JLabel("Category:"));
        form.add(categoryBox);
        form.add(new JLabel("Condition:"));
        form.add(conditionBox);

        JButton saveButton = new JButton("Save Changes");
        saveButton.addActionListener(e -> {
            String title = titleField.getText().trim();
            String description = descriptionArea.getText().trim();
            if (title.isEmpty() || priceField.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Please enter a title and price.");
                return;
            }
            try {
                double price = Double.parseDouble(priceField.getText());
                if (price < 0) {
                    JOptionPane.showMessageDialog(dialog, "Price cannot be negative.");
                    return;
                }
                int categoryID = categoryBox.getSelectedIndex() + 1;
                String condition = conditionBox.getSelectedItem().toString()
                        .toLowerCase().replace(" ", "_");
                updateListing(item.id, title, description, price,
                        categoryID, condition, dialog);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dialog, "Please enter a valid price.");
            }
        });

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(saveButton, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void updateListing(int listingID, String title, String description,
                               double price, int categoryID, String condition,
                               JDialog dialog) {
        try {
            Gson gson = new Gson();
            JsonObject data = new JsonObject();
            data.addProperty("title", title);
            data.addProperty("description", description);
            data.addProperty("price", price);
            data.addProperty("category_id", categoryID);
            data.addProperty("condition", condition);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://lakehead-students-shop.onrender.com/api/listings/" + listingID))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(gson.toJson(data)))
                    .build();
            HttpResponse<String> response = ApiClient.client.send(request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JOptionPane.showMessageDialog(dialog, "Listing updated successfully!");
                dialog.dispose();
                loadListings();
            } else {
                JOptionPane.showMessageDialog(dialog,
                        "Could not update listing:\n" + response.body());
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(dialog,
                    "Could not connect to the marketplace server.");
        }
    }

    // ---------------- deleteListing ----------------
    private void deleteListing(int listingID) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete this listing?",
                "Confirm Deletion", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://lakehead-students-shop.onrender.com/api/listings/" + listingID))
                    .DELETE().build();
            HttpResponse<String> response = ApiClient.client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JOptionPane.showMessageDialog(this, "Listing deleted successfully");
                loadListings();
            } else {
                JOptionPane.showMessageDialog(this, "Could not delete listing");
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this,
                    "Could not connect to the marketplace server");
        }
    }

    // ---------------- JSON parsing ----------------
    private static List<Listing> parseListings(String json) {
        JsonElement result = JsonParser.parseString(json);
        if (!result.isJsonArray()) {
            throw new IllegalArgumentException("Expected a JSON list from the server");
        }

        List<Listing> listings = new ArrayList<>();
        for (int i = 0; i < result.getAsJsonArray().size(); i++) {
            JsonElement element = result.getAsJsonArray().get(i);
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Expected a JSON listing object");
            }
            JsonObject fields = element.getAsJsonObject();
            if (!hasValue(fields, "id") || !hasValue(fields, "seller_id")
                    || !hasValue(fields, "title") || !hasValue(fields, "price_cents")) {
                throw new IllegalArgumentException("Missing listing fields");
            }
            listings.add(new Listing(
                    fields.get("id").getAsInt(),
                    fields.get("seller_id").getAsInt(),
                    fields.get("title").getAsString(),
                    fields.get("price_cents").getAsInt(),
                    getString(fields, "category_name"),
                    getString(fields, "condition"),
                    getString(fields, "seller_name"),
                    getString(fields, "description")
            ));
        }
        return listings;
    }

    private static boolean hasValue(JsonObject fields, String key) {
        return fields.has(key) && !fields.get(key).isJsonNull();
    }

    private static String getString(JsonObject fields, String key) {
        return hasValue(fields, key) ? fields.get(key).getAsString() : "";
    }

    private static class Listing {
        final int id;
        final int sellerID;
        final String title;
        final String category;
        final String condition;
        final String seller;
        final String description;
        final int priceCents;

        Listing(int id, int sellerID, String title, int priceCents,
                String category, String condition, String seller, String description) {
            this.id = id;
            this.sellerID = sellerID;
            this.title = title;
            this.priceCents = priceCents;
            this.category = category;
            this.condition = condition;
            this.seller = seller;
            this.description = description;
        }
    }
    public static void main(String[] args) {
    FlatLightLaf.setup();
    UIManager.put("Component.accentColor", new Color(0x2457A7));
    UIManager.put("Component.focusColor", new Color(0x2457A7));
    UIManager.put("Component.focusedBorderColor", new Color(0x2457A7));
    UIManager.put("Button.default.background", new Color(0x2457A7));
    UIManager.put("Button.default.foreground", Color.WHITE);
    UIManager.put("Button.default.hoverBackground", new Color(0x1D488D));
    UIManager.put("Button.default.pressedBackground", new Color(0x173C77));
    UIManager.put("Button.background", new Color(0xFFE08A));
    UIManager.put("Button.foreground", new Color(0x173C77));
    UIManager.put("Button.hoverBackground", new Color(0xFFD263));
    UIManager.put("Button.pressedBackground", new Color(0xF4BE3D));
    UIManager.put("Table.selectionBackground", new Color(0x2457A7));
    UIManager.put("Table.selectionForeground", Color.WHITE);
    SwingUtilities.invokeLater(() -> {
        new LoginScreen();
    });
}
}