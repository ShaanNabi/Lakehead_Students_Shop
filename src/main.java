import com.formdev.flatlaf.FlatLightLaf;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class main extends JFrame {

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
    private int listingRequest;
    private boolean loadingCategories;
    private boolean deletingListing;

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
        createListingButton.addActionListener(e -> openListingForm(null));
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
        int requestId = ++listingRequest;
        String searchText = searchField.getText().trim();
        searchButton.setEnabled(false);
        refreshButton.setEnabled(false);
        statusLabel.setText("Loading listings...");

        new SwingWorker<List<Listing>, Void>() {
            @Override
            protected List<Listing> doInBackground() throws Exception {
                String path = searchText.isEmpty() ? "/listings"
                        : "/listings?q=" + URLEncoder.encode(searchText, StandardCharsets.UTF_8);
                return parseListings(ApiClient.get(path));
            }

            @Override
            protected void done() {
                if (requestId != listingRequest) return;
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
                    statusLabel.setText("Could not load listings.");
                    JOptionPane.showMessageDialog(main.this, ApiClient.errorMessage(ex),
                            "Could not load listings", JOptionPane.ERROR_MESSAGE);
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

        JButton closeButton = new JButton("Close");
        closeButton.putClientProperty("FlatLaf.style",
                "background: #2457A7; foreground: #FFFFFF; "
                + "focusedBackground: #2457A7; focusedForeground: #FFFFFF; "
                + "hoverBackground: #1D488D; pressedBackground: #173C77; "
                + "default.background: #2457A7; default.foreground: #FFFFFF; "
                + "default.focusedBackground: #2457A7; default.focusedForeground: #FFFFFF; "
                + "default.hoverBackground: #1D488D; default.pressedBackground: #173C77");
        Object[] options = isOwner
                ? new Object[]{closeButton, "Edit Listing", "Delete Listing"}
                : new Object[]{closeButton, "Message Seller"};
        JOptionPane pane = new JOptionPane(details, JOptionPane.INFORMATION_MESSAGE,
                isOwner ? JOptionPane.YES_NO_CANCEL_OPTION : JOptionPane.YES_NO_OPTION,
                null, options, closeButton);
        closeButton.addActionListener(event -> pane.setValue(closeButton));

        JDialog dialog = pane.createDialog(this, "Listing details");
        dialog.getRootPane().setDefaultButton(closeButton);
        dialog.setVisible(true);
        dialog.dispose();

        Object choice = pane.getValue();
        if ("Edit Listing".equals(choice)) {
            openListingForm(item);
        } else if ("Delete Listing".equals(choice)) {
            deleteListing(item.id);
        } else if ("Message Seller".equals(choice)) {
            MessageWindow chat = new MessageWindow(this, userID, item.id, item.seller, item.title);
            chat.setVisible(true);
        }
    }

    // ---------------- Inbox: list all conversations for the current user ----------------
    private void openInbox() {
        new SwingWorker<List<Convo>, Void>() {
            @Override protected List<Convo> doInBackground() throws Exception {
                JsonArray arr = ApiClient.get("/conversations").getAsJsonArray();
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
                    Convo[] choices = convos.toArray(Convo[]::new);
                    Convo c = (Convo) JOptionPane.showInputDialog(
                            main.this, "Pick a conversation:", "Inbox",
                            JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]);
                    if (c == null) return;
                    new MessageWindow(main.this, userID, c.listingId,
                            "Conversation " + c.id, c.listingTitle, c.id).setVisible(true);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(main.this,
                            "Could not load inbox:\n" + ApiClient.errorMessage(ex));
                }
            }
        }.execute();
    }

    private record Convo(int id, int listingId, String listingTitle, String lastMessage) {
        @Override public String toString() {
            String preview = lastMessage.length() > 40 ? lastMessage.substring(0, 40) + "..." : lastMessage;
            return listingTitle + "  -  " + preview;
        }
    }

    private record Category(int id, String name) {
        @Override public String toString() {
            return name;
        }
    }

    private enum Condition {
        NEW("New"), LIKE_NEW("Like new"), USED("Used"), FAIR("Fair");

        private final String label;

        Condition(String label) {
            this.label = label;
        }

        @Override public String toString() {
            return label;
        }

        String apiValue() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private void openListingForm(Listing item) {
        if (loadingCategories) return;
        loadingCategories = true;
        createListingButton.setEnabled(false);
        new SwingWorker<Category[], Void>() {
            @Override protected Category[] doInBackground() throws Exception {
                JsonArray result = ApiClient.get("/categories").getAsJsonArray();
                Category[] categories = new Category[result.size()];
                for (int i = 0; i < result.size(); i++) {
                    JsonObject category = result.get(i).getAsJsonObject();
                    categories[i] = new Category(category.get("id").getAsInt(),
                            category.get("name").getAsString());
                }
                if (categories.length == 0) {
                    throw new IllegalStateException("No listing categories are available.");
                }
                return categories;
            }

            @Override protected void done() {
                try {
                    showListingForm(item, get());
                } catch (Exception error) {
                    JOptionPane.showMessageDialog(main.this, ApiClient.errorMessage(error),
                            "Could not open listing form", JOptionPane.ERROR_MESSAGE);
                } finally {
                    loadingCategories = false;
                    createListingButton.setEnabled(true);
                }
            }
        }.execute();
    }

    private void showListingForm(Listing item, Category[] categories) {
        boolean editing = item != null;
        JDialog dialog = new JDialog(this, editing ? "Edit Listing" : "Create Listing", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setSize(450, 450);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        JTextField titleField = new JTextField(editing ? item.title : "");
        JTextArea descriptionArea = new JTextArea(editing ? item.description : "", 4, 20);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        JTextField priceField = new JTextField(editing
                ? BigDecimal.valueOf(item.priceCents, 2).toPlainString() : "");
        JComboBox<Category> categoryBox = new JComboBox<>(categories);
        JComboBox<Condition> conditionBox = new JComboBox<>(Condition.values());
        if (editing) {
            categoryBox.setSelectedIndex(-1);
            for (Category category : categories) {
                if (category.id == item.categoryId) {
                    categoryBox.setSelectedItem(category);
                    break;
                }
            }
            conditionBox.setSelectedIndex(-1);
            for (Condition condition : Condition.values()) {
                if (condition.apiValue().equals(item.condition)) {
                    conditionBox.setSelectedItem(condition);
                    break;
                }
            }
        }

        form.add(new JLabel("Item Title"));
        form.add(titleField);
        form.add(new JLabel("Description:"));
        form.add(new JScrollPane(descriptionArea));
        form.add(new JLabel("Price ($):"));
        form.add(priceField);
        form.add(new JLabel("Category:"));
        form.add(categoryBox);
        form.add(new JLabel("Condition:"));
        form.add(conditionBox);

        JButton submitButton = new JButton(editing ? "Save Changes" : "Post Listing");
        submitButton.addActionListener(event -> {
            String title = titleField.getText().trim();
            Category category = (Category) categoryBox.getSelectedItem();
            Condition condition = (Condition) conditionBox.getSelectedItem();
            if (title.isEmpty() || category == null || condition == null) {
                JOptionPane.showMessageDialog(dialog, "Enter a title and choose a category and condition.");
                return;
            }

            BigDecimal price;
            try {
                price = new BigDecimal(priceField.getText().trim());
                if (price.signum() < 0 || price.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE, 2)) > 0) {
                    throw new NumberFormatException();
                }
                price = price.setScale(2, RoundingMode.UNNECESSARY);
            } catch (NumberFormatException | ArithmeticException error) {
                JOptionPane.showMessageDialog(dialog, "Enter a price from $0 to $21,474,836.47 with up to two decimal places.");
                return;
            }

            JsonObject data = new JsonObject();
            data.addProperty("title", title);
            data.addProperty("description", descriptionArea.getText().trim());
            data.addProperty("price", price);
            data.addProperty("category_id", category.id);
            data.addProperty("condition", condition.apiValue());

            submitButton.setEnabled(false);
            dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            new SwingWorker<Void, Void>() {
                @Override protected Void doInBackground() throws Exception {
                    ApiClient.request(editing ? "PUT" : "POST",
                            editing ? "/listings/" + item.id : "/listings", data, editing ? 200 : 201);
                    return null;
                }

                @Override protected void done() {
                    try {
                        get();
                        JOptionPane.showMessageDialog(dialog,
                                editing ? "Listing updated successfully." : "Listing posted successfully.");
                        dialog.dispose();
                        loadListings();
                    } catch (Exception error) {
                        JOptionPane.showMessageDialog(dialog, ApiClient.errorMessage(error),
                                "Could not save listing", JOptionPane.ERROR_MESSAGE);
                    } finally {
                        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                        submitButton.setEnabled(true);
                    }
                }
            }.execute();
        });

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(submitButton, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void deleteListing(int listingID) {
        if (deletingListing) return;
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete this listing?",
                "Confirm Deletion", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        deletingListing = true;
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                ApiClient.request("DELETE", "/listings/" + listingID, null, 200);
                return null;
            }

            @Override protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(main.this, "Listing deleted successfully.");
                    loadListings();
                } catch (Exception error) {
                    JOptionPane.showMessageDialog(main.this, ApiClient.errorMessage(error),
                            "Could not delete listing", JOptionPane.ERROR_MESSAGE);
                } finally {
                    deletingListing = false;
                }
            }
        }.execute();
    }

    private static List<Listing> parseListings(JsonElement result) {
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
                    || !hasValue(fields, "title") || !hasValue(fields, "price_cents")
                    || !hasValue(fields, "category_id")) {
                throw new IllegalArgumentException("Missing listing fields");
            }
            listings.add(new Listing(
                    fields.get("id").getAsInt(),
                    fields.get("seller_id").getAsInt(),
                    fields.get("title").getAsString(),
                    fields.get("price_cents").getAsInt(),
                    fields.get("category_id").getAsInt(),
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
        final int categoryId;
        final String title;
        final String category;
        final String condition;
        final String seller;
        final String description;
        final int priceCents;

        Listing(int id, int sellerID, String title, int priceCents, int categoryId,
                String category, String condition, String seller, String description) {
            this.id = id;
            this.sellerID = sellerID;
            this.title = title;
            this.priceCents = priceCents;
            this.categoryId = categoryId;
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
    UIManager.put("Button.default.focusedBackground", new Color(0x2457A7));
    UIManager.put("Button.default.focusedForeground", Color.WHITE);
    UIManager.put("Button.default.hoverBackground", new Color(0x1D488D));
    UIManager.put("Button.default.pressedBackground", new Color(0x173C77));
    UIManager.put("Button.background", new Color(0xFFE08A));
    UIManager.put("Button.foreground", new Color(0x173C77));
    UIManager.put("Button.focusedBackground", new Color(0xFFE08A));
    UIManager.put("Button.hoverBackground", new Color(0xFFD263));
    UIManager.put("Button.pressedBackground", new Color(0xF4BE3D));
    UIManager.put("Table.selectionBackground", new Color(0x2457A7));
    UIManager.put("Table.selectionForeground", Color.WHITE);
    SwingUtilities.invokeLater(() -> {
        new LoginScreen();
    });
}
}