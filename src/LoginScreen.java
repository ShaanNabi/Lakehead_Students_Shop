import java.awt.Color;
import java.awt.GridLayout;
import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.BorderFactory;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;

public class LoginScreen extends JFrame {

    private JTextField emailField;
    private JPasswordField passwordField;
    private JButton loginButton;
    private JLabel messageLabel;
    private JButton signUpButton;

    public LoginScreen() {
        setTitle("Login");
        setSize(400, 300);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // create the panel to display everything
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        // place the login text at the top of the screen
        JLabel titleLabel = new JLabel("Login", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 22));
        titleLabel.setOpaque(true);
        titleLabel.setBackground(new Color(0x2457A7));
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 5, 0, new Color(0xFFD263)),
                BorderFactory.createEmptyBorder(13, 10, 13, 10)));
        panel.add(titleLabel, BorderLayout.NORTH);

        // create the email and password fields
        JPanel formPanel = new JPanel(new GridLayout(2, 2, 10, 10));

        JLabel emailLabel = new JLabel("Email:");
        emailField = new JTextField();
        formPanel.add(emailLabel);
        formPanel.add(emailField);

        JLabel passwordLabel = new JLabel("Password:");
        passwordField = new JPasswordField();
        formPanel.add(passwordLabel);
        formPanel.add(passwordField);

        panel.add(formPanel, BorderLayout.CENTER);

        // add the message informing the user if the login was successful or not
        JPanel bottomPanel = new JPanel(new BorderLayout(5, 5));
        messageLabel = new JLabel(" ", SwingConstants.CENTER);
        bottomPanel.add(messageLabel, BorderLayout.NORTH);

        // panel for the buttons
        JPanel buttonsPanel = new JPanel(new BorderLayout());

        // create the login and sign up buttons
        loginButton = new JButton("Login");
        getRootPane().setDefaultButton(loginButton);
        loginButton.addActionListener(e -> checkInput());
        buttonsPanel.add(loginButton, BorderLayout.EAST);

        signUpButton = new JButton("Create an account");
        // check if the users clicks it and send them to the sign up screen
        signUpButton.addActionListener(e -> {
            new SignUpScreen();
            dispose();
        });
        buttonsPanel.add(signUpButton, BorderLayout.WEST);

        bottomPanel.add(buttonsPanel, BorderLayout.SOUTH);
        panel.add(bottomPanel, BorderLayout.SOUTH);

        add(panel);
        setVisible(true);
    }

    private void checkInput() {
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());

        // check if the user has entered an email or password
        if (email.isEmpty() || password.isEmpty()) {
            messageLabel.setText("Please enter email and password.");
            return;
        }

        // Disable button while logging in so they can't spam it
        loginButton.setEnabled(false);
        signUpButton.setEnabled(false);
        messageLabel.setText("Logging in...");

        // Run the API call in the background so the UI doesn't freeze
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                // Calls your Python backend (ApiClient) using the email
                return ApiClient.login(email, password);
            }

            @Override
            protected void done() {
                loginButton.setEnabled(true);
                signUpButton.setEnabled(true);
                try {
                    int sqliteUserID = get();

                    if (sqliteUserID != -1) {
                        messageLabel.setText("Login successful!");
                        // Open the marketplace with the logged-in user's ID
                        main marketplace = new main(sqliteUserID);
                        marketplace.setVisible(true);
                        dispose(); // Close the login window
                    } else {
                        messageLabel.setText("Invalid email or account not found.");
                        passwordField.setText("");
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    messageLabel.setText(cause instanceof IllegalStateException ? cause.getMessage() : "Could not connect to the marketplace server.");
                    ex.printStackTrace();
                }
            }
        }.execute();
    }

    public static void main(String[] args) {
        new LoginScreen();
    }
}