import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class FinanceManager {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginFrame::new);
    }
}

// --------------------- LoginFrame ---------------------
class LoginFrame extends JFrame {
    private JTextField userField;
    private JPasswordField passField;
    private Connection conn;

    public LoginFrame() {
        setTitle("Login / Register");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // Fullscreen frame
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setLayout(new GridBagLayout()); 
        getContentPane().setBackground(new Color(245,245,245));

        initDB();

        // Small login panel
        JPanel loginPanel = new JPanel(new GridBagLayout());
        loginPanel.setPreferredSize(new Dimension(400, 250));
        loginPanel.setBackground(Color.WHITE);
        loginPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(200,200,200)),
                BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10,10,10,10);
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.NONE;

        userField = new JTextField(15);
        passField = new JPasswordField(15);
        JButton loginBtn = new JButton("Login");
        JButton regBtn = new JButton("Register");

        gbc.gridx = 0; gbc.gridy = 0; loginPanel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; loginPanel.add(userField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; loginPanel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; loginPanel.add(passField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; loginPanel.add(loginBtn, gbc);
        gbc.gridx = 1; gbc.gridy = 2; loginPanel.add(regBtn, gbc);

        loginBtn.setBackground(new Color(0,123,255)); loginBtn.setForeground(Color.WHITE);
        regBtn.setBackground(new Color(40,167,69)); regBtn.setForeground(Color.WHITE);

        loginBtn.addActionListener(e -> login());
        regBtn.addActionListener(e -> register());

        add(loginPanel);
        setVisible(true);
    }

    private void initDB() {
        try {
            Class.forName("org.sqlite.JDBC");
            conn = DriverManager.getConnection("jdbc:sqlite:finance.db");
            Statement st = conn.createStatement();
            st.execute("CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE, password TEXT)");
            st.execute("CREATE TABLE IF NOT EXISTS transactions(id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER, date TEXT, category TEXT, description TEXT, amount REAL)");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "DB Init Error: " + e.getMessage());
        }
    }

    private void register() {
        String user = userField.getText().trim();
        String pass = new String(passField.getPassword());
        if(user.isEmpty() || pass.isEmpty()){
            JOptionPane.showMessageDialog(this,"Enter username and password");
            return;
        }
        try {
            PreparedStatement ps = conn.prepareStatement("INSERT INTO users(username,password) VALUES(?,?)");
            ps.setString(1, user);
            ps.setString(2, pass);
            ps.executeUpdate();
            JOptionPane.showMessageDialog(this,"User registered successfully");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this,"Register failed: " + ex.getMessage());
        }
    }

    private void login() {
        String user = userField.getText().trim();
        String pass = new String(passField.getPassword());
        try {
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE username=? AND password=?");
            ps.setString(1, user);
            ps.setString(2, pass);
            ResultSet rs = ps.executeQuery();
            if(rs.next()){
                int userId = rs.getInt("id");
                dispose();
                new FinanceFrame(userId, conn);
            } else {
                JOptionPane.showMessageDialog(this,"Invalid credentials");
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this,"Login failed: " + ex.getMessage());
        }
    }
}

// --------------------- FinanceFrame ---------------------
class FinanceFrame extends JFrame {
    private JTable table;
    private DefaultTableModel model;
    private JTextField dateField, catField, descField, amtField;
    private Connection conn;
    private int userId;
    private List<Integer> rowIds = new ArrayList<>();

    public FinanceFrame(int userId, Connection conn) {
        this.userId = userId;
        this.conn = conn;
        setTitle("Finance Manager - User " + userId);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setLocationRelativeTo(null);

        JPanel input = new JPanel(new GridBagLayout());
        input.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        input.setBackground(new Color(230, 245, 255));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5,5,5,5);
        gbc.fill = GridBagConstraints.NONE;

        Dimension fieldSize = new Dimension(180, 28);

        dateField = new JTextField(); dateField.setPreferredSize(fieldSize);
        catField = new JTextField(); catField.setPreferredSize(fieldSize);
        descField = new JTextField(); descField.setPreferredSize(fieldSize);
        amtField = new JTextField(); amtField.setPreferredSize(fieldSize);

        JButton addBtn = new JButton("Add"); 
        JButton delBtn = new JButton("Delete"); 
        JButton logoutBtn = new JButton("Logout");

        gbc.gridx=0; gbc.gridy=0; input.add(new JLabel("Date (YYYY-MM-DD):"), gbc);
        gbc.gridx=1; input.add(dateField, gbc);
        gbc.gridx=0; gbc.gridy=1; input.add(new JLabel("Category:"), gbc);
        gbc.gridx=1; input.add(catField, gbc);
        gbc.gridx=0; gbc.gridy=2; input.add(new JLabel("Description:"), gbc);
        gbc.gridx=1; input.add(descField, gbc);
        gbc.gridx=0; gbc.gridy=3; input.add(new JLabel("Amount:"), gbc);
        gbc.gridx=1; input.add(amtField, gbc);
        gbc.gridx=0; gbc.gridy=4; input.add(addBtn, gbc);

        model = new DefaultTableModel(new String[]{"Date","Category","Description","Amount"},0);
        table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setFillsViewportHeight(true);
        table.setRowHeight(28);
        table.getTableHeader().setBackground(new Color(0,123,255));
        table.getTableHeader().setForeground(Color.WHITE);

        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable table,Object value,boolean isSelected,boolean hasFocus,int row,int column){
                Component c = super.getTableCellRendererComponent(table,value,isSelected,hasFocus,row,column);
                c.setBackground(isSelected? new Color(0,123,255): row%2==0? Color.WHITE:new Color(220,235,255));
                c.setForeground(isSelected? Color.WHITE: Color.BLACK);
                return c;
            }
        });

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));

        addBtn.setBackground(new Color(0,123,255)); addBtn.setForeground(Color.WHITE);
        delBtn.setBackground(new Color(220,53,69)); delBtn.setForeground(Color.WHITE);
        logoutBtn.setBackground(new Color(108,117,125)); logoutBtn.setForeground(Color.WHITE);

        addBtn.addActionListener(e->addTransaction());
        delBtn.addActionListener(e->deleteTransaction());
        logoutBtn.addActionListener(e->logout());

        setLayout(new BorderLayout());
        add(input, BorderLayout.NORTH);
        add(sp, BorderLayout.CENTER);

        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT,20,10));
        south.add(delBtn); south.add(logoutBtn);
        south.setBackground(new Color(230,245,255));
        add(south, BorderLayout.SOUTH);

        loadTransactions();
        setVisible(true);
    }

    private void loadTransactions(){
        model.setRowCount(0); rowIds.clear();
        try{
            PreparedStatement ps = conn.prepareStatement("SELECT * FROM transactions WHERE user_id=? ORDER BY id");
            ps.setInt(1,userId); ResultSet rs = ps.executeQuery();
            while(rs.next()){
                model.addRow(new Object[]{rs.getString("date"),rs.getString("category"),rs.getString("description"),rs.getDouble("amount")});
                rowIds.add(rs.getInt("id"));
            }
        } catch(Exception e){ JOptionPane.showMessageDialog(this,"Load Error: "+e.getMessage()); }
    }

    private void addTransaction(){
        String date=dateField.getText().trim(),cat=catField.getText().trim(),desc=descField.getText().trim(),amtStr=amtField.getText().trim();
        if(date.isEmpty()||cat.isEmpty()||amtStr.isEmpty()){ msg("Date, Category, Amount required"); return; }
        SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd"); sdf.setLenient(false);
        Date transDate;
        try{ transDate=sdf.parse(date); } catch(ParseException pe){
            msg(date.matches("\\d{4}-\\d{2}-\\d{2}")? "Invalid date. Please check month and day." : "Invalid date format. Use YYYY-MM-DD.");
            return;
        }
        if(transDate.after(new Date())){ msg("Transaction date cannot be in the future"); return; }
        try{
            double amt=Double.parseDouble(amtStr);
            PreparedStatement ps=conn.prepareStatement("INSERT INTO transactions(user_id,date,category,description,amount) VALUES(?,?,?,?,?)");
            ps.setInt(1,userId); ps.setString(2,date); ps.setString(3,cat); ps.setString(4,desc); ps.setDouble(5,amt); ps.executeUpdate();
            loadTransactions(); clearFields();
        } catch(NumberFormatException nfe){ msg("Amount must be numeric."); } catch(Exception e){ msg("Error: "+e.getMessage()); }
    }

    private void deleteTransaction(){
        int row=table.getSelectedRow(); if(row==-1){ msg("Select a row"); return; }
        int id=rowIds.get(row);
        try{ PreparedStatement ps=conn.prepareStatement("DELETE FROM transactions WHERE id=? AND user_id=?");
            ps.setInt(1,id); ps.setInt(2,userId); ps.executeUpdate(); loadTransactions();
        } catch(Exception e){ msg("Delete Error: "+e.getMessage()); }
    }

    private void logout(){ dispose(); SwingUtilities.invokeLater(LoginFrame::new); }
    private void clearFields(){ dateField.setText(""); catField.setText(""); descField.setText(""); amtField.setText(""); }
    private void msg(String s){ JOptionPane.showMessageDialog(this,s);}
}
