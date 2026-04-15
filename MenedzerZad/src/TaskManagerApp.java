import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

class Task {
    int id;
    String title;
    String description;
    boolean isDone;

    public Task(int id, String title, String description, boolean isDone) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.isDone = isDone;
    }
}

class LoadTasksWorker extends SwingWorker<List<Task>, Void> {
    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private JButton loadButton;

    public LoadTasksWorker(DefaultTableModel tableModel, JLabel statusLabel, JButton loadButton) {
        this.tableModel = tableModel;
        this.statusLabel = statusLabel;
        this.loadButton = loadButton;
    }

    @Override
    protected List<Task> doInBackground() throws Exception {
        Thread.sleep(4000);

        List<Task> tasks = new ArrayList<>();
        String url = "jdbc:sqlite:tasks.db";

        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM tasks")) {

            while (rs.next()) {
                tasks.add(new Task(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("description"),
                        rs.getBoolean("is_done")
                ));
            }
        }
        return tasks;
    }

    @Override
    protected void done() {
        try {
            List<Task> tasks = get();
            tableModel.setRowCount(0);

            for (Task t : tasks) {
                tableModel.addRow(new Object[]{t.id, t.title, t.description, t.isDone});
            }

            statusLabel.setText("Gotowe. Wczytano " + tasks.size() + " zadań.");
        } catch (Exception e) {
            statusLabel.setText("Błąd ładowania danych");
            e.printStackTrace();
        }
        loadButton.setEnabled(true);
    }
}

// WORKER: ADD TASK
class AddTaskWorker extends SwingWorker<Boolean, Void> {
    private String title;
    private String description;
    private JLabel statusLabel;
    private Runnable refreshCallback;

    public AddTaskWorker(String title, String description, JLabel statusLabel, Runnable refreshCallback) {
        this.title = title;
        this.description = description;
        this.statusLabel = statusLabel;
        this.refreshCallback = refreshCallback;
    }

    @Override
    protected Boolean doInBackground() {
        String url = "jdbc:sqlite:tasks.db";
        String sql = "INSERT INTO tasks(title, description, is_done) VALUES(?,?,?)";

        try (Connection conn = DriverManager.getConnection(url);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, title);
            pstmt.setString(2, description);
            pstmt.setBoolean(3, false);
            pstmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    protected void done() {
        try {
            if (get()) {
                statusLabel.setText("Dodano zadanie");
                refreshCallback.run();
            } else {
                statusLabel.setText("Błąd dodawania zadania");
            }
        } catch (Exception e) {
            statusLabel.setText("Błąd");
        }
    }
}

public class TaskManagerApp extends JFrame {

    private DefaultTableModel tableModel;
    private JLabel statusLabel;

    public TaskManagerApp() {
        setTitle("Task Manager");
        setSize(600, 400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        tableModel = new DefaultTableModel(new Object[]{"id", "tytul", "opis", "zrobione"}, 0);
        JTable table = new JTable(tableModel);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // TOP PANEL
        JPanel topPanel = new JPanel();
        JButton loadButton = new JButton("wczytaj zadania");
        JButton addButton = new JButton("dodaj zadanie");

        topPanel.add(loadButton);
        topPanel.add(addButton);
        add(topPanel, BorderLayout.NORTH);

        // STATUS
        statusLabel = new JLabel("status gotowy");
        add(statusLabel, BorderLayout.SOUTH);

        // LOAD ACTION
        loadButton.addActionListener((ActionEvent e) -> {
            statusLabel.setText("ladowanie");
            loadButton.setEnabled(false);

            new LoadTasksWorker(tableModel, statusLabel, loadButton).execute();
        });

        // ADD ACTION
        addButton.addActionListener(e -> {
            String title = JOptionPane.showInputDialog("Podaj tytul:");
            String desc = JOptionPane.showInputDialog("Podaj opis");

            if (title != null && !title.isEmpty()) {
                new AddTaskWorker(title, desc, statusLabel, () -> {
                    new LoadTasksWorker(tableModel, statusLabel, loadButton).execute();
                }).execute();
            }
        });

        initDatabase();
    }

    private void initDatabase() {
        String url = "jdbc:sqlite:tasks.db";
        String sql = "CREATE TABLE IF NOT EXISTS tasks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "description TEXT," +
                "is_done BOOLEAN NOT NULL" +
                ")";

        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TaskManagerApp().setVisible(true));
    }
}
