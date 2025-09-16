import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.text.ParseException;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;

public class FinanceManager {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginFrame::new);
    }
}

class LoginFrame extends JFrame {
    private JTextField userField;
    private JPasswordField passField;
    private Connection conn;

    public LoginFrame() {
        setTitle("Login / Register");
        setSize(350, 180);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initDB();

        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));
        userField = new JTextField();
        passField = new JPasswordField();
        JButton loginBtn = new JButton("Login");
        JButton regBtn = new JButton("Register");

        panel.add(new JLabel("Username:")); panel.add(userField);
        panel.add(new JLabel("Password:")); panel.add(passField);
        panel.add(loginBtn); panel.add(regBtn);

        loginBtn.addActionListener(e -> login());
        regBtn.addActionListener(e -> register());

        add(panel);
        setVisible(true);
    }

    // SQLite DB + tables auto-creation
    private void initDB() {
        try {
            Class.forName("org.sqlite.JDBC");
            conn = DriverManager.getConnection("jdbc:sqlite:finance.db");
            Statement st = conn.createStatement();
            st.execute("CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE, password TEXT)");
            st.execute("CREATE TABLE IF NOT EXISTS transactions (id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER, date TEXT, category TEXT, description TEXT, amount REAL, FOREIGN KEY(user_id) REFERENCES users(id))");
        } catch(Exception e) {
            JOptionPane.showMessageDialog(this,"DB Error: "+e.getMessage());
        }
    }

    private void register() {
        String u = userField.getText().trim();
        String p = new String(passField.getPassword()).trim();
        if(u.isEmpty() || p.isEmpty()){ msg("Enter all fields"); return;}
        try {
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE username=?");
            ps.setString(1, u);
            if(ps.executeQuery().next()){ msg("Username exists"); return;}
            ps = conn.prepareStatement("INSERT INTO users(username,password) VALUES(?,?)");
            ps.setString(1, u); ps.setString(2, p); ps.executeUpdate();
            msg("Registered! Login now.");
        } catch(Exception e){ msg("Error: "+e.getMessage()); }
    }

    private void login() {
        String u = userField.getText().trim();
        String p = new String(passField.getPassword()).trim();
        if(u.isEmpty() || p.isEmpty()){ msg("Enter all fields"); return;}
        try {
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE username=? AND password=?");
            ps.setString(1, u); ps.setString(2, p);
            ResultSet rs = ps.executeQuery();
            if(rs.next()){
                int userId = rs.getInt("id");
                new FinanceFrame(userId, conn);
                dispose();
            } else msg("Invalid credentials");
        } catch(Exception e){ msg("Error: "+e.getMessage()); }
    }

    private void msg(String s){ JOptionPane.showMessageDialog(this,s);}
}

// Finance Frame
class FinanceFrame extends JFrame {
    private JTable table;
    private DefaultTableModel model;
    private JTextField dateField, catField, descField, amtField;
    private Connection conn;
    private int userId;
    private List<Integer> rowIds = new ArrayList<>(); // hidden IDs

    public FinanceFrame(int userId, Connection conn) {
        this.userId = userId;
        this.conn = conn;
        setTitle("Finance Manager - User "+userId);
        setSize(700,400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel input = new JPanel(new GridLayout(2,5,5,5));
        dateField = new JTextField(); catField = new JTextField(); descField = new JTextField(); amtField = new JTextField();
        JButton addBtn = new JButton("Add"); JButton delBtn = new JButton("Delete"); JButton logoutBtn = new JButton("Logout");

        input.add(new JLabel("Date (YYYY-MM-DD):")); input.add(new JLabel("Category:")); input.add(new JLabel("Description:")); input.add(new JLabel("Amount:")); input.add(new JLabel(""));
        input.add(dateField); input.add(catField); input.add(descField); input.add(amtField); input.add(addBtn);

        model = new DefaultTableModel(new String[]{"Date","Category","Description","Amount"},0);
        table = new JTable(model);
        JScrollPane sp = new JScrollPane(table);

        addBtn.addActionListener(e -> addTransaction());
        delBtn.addActionListener(e -> deleteTransaction());
        logoutBtn.addActionListener(e -> logout());

        setLayout(new BorderLayout());
        add(input, BorderLayout.NORTH);
        add(sp, BorderLayout.CENTER);

        JPanel south = new JPanel(new FlowLayout());
        south.add(delBtn); south.add(logoutBtn);
        add(south, BorderLayout.SOUTH);

        loadTransactions();
        setVisible(true);
    }

    private void loadTransactions() {
        model.setRowCount(0);
        rowIds.clear();
        try {
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM transactions WHERE user_id=? ORDER BY id");
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            while(rs.next()) {
                model.addRow(new Object[]{rs.getString("date"), rs.getString("category"), rs.getString("description"), rs.getDouble("amount")});
                rowIds.add(rs.getInt("id"));
            }
        } catch(Exception e){ JOptionPane.showMessageDialog(this,"Load Error: "+e.getMessage()); }
    }

    // 
    private void addTransaction() {
        String date = dateField.getText().trim(), cat = catField.getText().trim(), desc = descField.getText().trim(), amtStr = amtField.getText().trim();
        if(date.isEmpty()||cat.isEmpty()||amtStr.isEmpty()){ msg("Date, Category, Amount required"); 
        return;
    }

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setLenient(false);

        Date transDate;
        try {
            transDate = sdf.parse(date); // will throw ParseException for invalid format or invalid day/month
        } catch (ParseException pe) {
            if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) {
                msg("Invalid date format. Use YYYY-MM-DD.");
            } else {
                msg("Invalid date. Please check month and day.");
            }
            return;
        }

        // Future date check
        if (transDate.after(new Date())) {
            msg("Transaction date cannot be in the future");
            return;
        }

        try {
            double amt = Double.parseDouble(amtStr);
            PreparedStatement ps = conn.prepareStatement("INSERT INTO transactions(user_id,date,category,description,amount) VALUES(?,?,?,?,?)");
            ps.setInt(1,userId); ps.setString(2,date); ps.setString(3,cat); ps.setString(4,desc); ps.setDouble(5,amt);
            ps.executeUpdate();
            loadTransactions(); clearFields();
        } catch(NumberFormatException nfe) {
            msg("Amount must be numeric.");
        } catch(Exception e){ msg("Error: "+e.getMessage()); }
    }

    private void deleteTransaction() {
        int row = table.getSelectedRow();
        if(row==-1){ msg("Select a row"); return;}
        int id = rowIds.get(row); // get correct hidden id
        try {
            PreparedStatement ps = conn.prepareStatement("DELETE FROM transactions WHERE id=? AND user_id=?");
            ps.setInt(1,id); ps.setInt(2,userId); ps.executeUpdate(); loadTransactions();
        } catch(Exception e){ msg("Delete Error: "+e.getMessage()); }
    }

    private void logout() {
        dispose();
        SwingUtilities.invokeLater(LoginFrame::new);
    }

    private boolean isValidDate(String date){
        try{ new SimpleDateFormat("yyyy-MM-dd").parse(date); return true;} catch(Exception e){ return false;}
    }

    private void clearFields() { dateField.setText(""); catField.setText(""); descField.setText(""); amtField.setText("");}
    private void msg(String s){ JOptionPane.showMessageDialog(this,s);}
}
