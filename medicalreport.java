package application;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.Serializable;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class Main {
    
    private static final int SERVER_PORT = 8080;

    public static void main(String[] args) {
        
        DBHelper.initializeDatabase();
        ReportServer server = new ReportServer();
        Thread serverThread = new Thread(server);
        serverThread.setDaemon(true); 
        serverThread.start();
        SwingUtilities.invokeLater(() -> {
            ReportUI.createAndShowGUI(SERVER_PORT);
        });
        
    }
    private static class DBHelper {
        private static final String URL = "jdbc:mysql://localhost:3306/medical_reports_db";
        private static final String USER = "root";
        private static final String PASSWORD = "12345";

        public static Connection getConnection() throws SQLException {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                System.err.println("MySQL JDBC Driver not found!");
            }
            return DriverManager.getConnection(URL, USER, PASSWORD);
        }

        public static void initializeDatabase() {
            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {

                System.out.println("Initializing database...");

                stmt.executeUpdate("DROP TABLE IF EXISTS test_results;");
                stmt.executeUpdate("DROP TABLE IF EXISTS patients;");

                stmt.executeUpdate("CREATE TABLE patients (" +
                        "id INT PRIMARY KEY, " + 
                        "name VARCHAR(100) NOT NULL, " +
                        "age INT NOT NULL, " +
                        "gender VARCHAR(10) NOT NULL, " +
                        "admission_date DATE);");

                stmt.executeUpdate("CREATE TABLE test_results (" +
                        "id INT AUTO_INCREMENT PRIMARY KEY, " +
                        "patient_id INT, " +
                        "test_name VARCHAR(100) NOT NULL, " +
                        "result_value VARCHAR(255) NOT NULL, " +
                        "reference_range VARCHAR(100), " +
                        "FOREIGN KEY (patient_id) REFERENCES patients(id));");

                stmt.executeUpdate("INSERT INTO patients (id, name, age, gender, admission_date) VALUES (101, 'Alice Johnson', 45, 'Female', '2024-10-25');");
                stmt.executeUpdate("INSERT INTO patients (id, name, age, gender, admission_date) VALUES (102, 'Robert Smith', 62, 'Male', '2024-10-28');");
                stmt.executeUpdate("INSERT INTO patients (id, name, age, gender, admission_date) VALUES (103, 'Charles Babbage', 30, 'Male', '2024-11-01');");

                stmt.executeUpdate("INSERT INTO test_results (patient_id, test_name, result_value, reference_range) VALUES (101, 'Complete Blood Count (CBC)', 'WBC: 9.2, RBC: 4.5', 'WBC: 4.5-11.0, RBC: 4.0-5.5');");
                stmt.executeUpdate("INSERT INTO test_results (patient_id, test_name, result_value, reference_range) VALUES (101, 'Blood Glucose', '115 mg/dL', '< 100 mg/dL');");
                stmt.executeUpdate("INSERT INTO test_results (patient_id, test_name, result_value, reference_range) VALUES (102, 'Lipid Panel', 'Total Chol: 220 mg/dL', '< 200 mg/dL');");
                stmt.executeUpdate("INSERT INTO test_results (patient_id, test_name, result_value, reference_range) VALUES (103, 'Liver Function Test', 'ALT: 35 U/L, AST: 28 U/L', 'ALT: < 40 U/L, AST: < 35 U/L');");

                System.out.println("Database initialization complete.");

            } catch (SQLException e) {
                System.err.println("Database initialization failed: " + e.getMessage());
                System.err.println("Make sure MySQL is running and connection details in DBHelper are correct.");
            }
        }
    }
    

    private static class Patient implements Serializable {
        private static final long serialVersionUID = 1L;
        private int id;
        private String name;
        private int age;
        private String gender;
        private String admissionDate;

        public Patient(int id, String name, int age, String gender, String admissionDate) {
            this.id = id;
            this.name = name;
            this.age = age;
            this.gender = gender;
            this.admissionDate = admissionDate;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public int getAge() { return age; }
        public String getGender() { return gender; }
        public String getAdmissionDate() { return admissionDate; }

        public void setName(String name) { this.name = name; }
        public void setAge(int age) { this.age = age; }
    }

    private static class TestResult implements Serializable {
        private static final long serialVersionUID = 1L;
        private int id;
        private int patientId;
        private String testName;
        private String resultValue;
        private String referenceRange;

        public TestResult(int id, int patientId, String testName, String resultValue, String referenceRange) {
            this.id = id;
            this.patientId = patientId;
            this.testName = testName;
            this.resultValue = resultValue;
            this.referenceRange = referenceRange;
        }

        public String getTestName() { return testName; }
        public String getResultValue() { return resultValue; }
        public String getReferenceRange() { return referenceRange; }
    }

    private static class PatientDAO {

        public Patient getPatientById(int patientId) {
            String sql = "SELECT id, name, age, gender, admission_date FROM patients WHERE id = ?";
            
            try (Connection conn = DBHelper.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setInt(1, patientId);
                ResultSet rs = pstmt.executeQuery();

                if (rs.next()) {
                    return new Patient(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getInt("age"),
                        rs.getString("gender"),
                        rs.getString("admission_date")
                    );
                }
            } catch (SQLException e) {
                System.err.println("Error fetching patient: " + e.getMessage());
            }
            return null;
        }
    }

    private static class TestResultDAO {

        public List<TestResult> getResultsByPatientId(int patientId) {
            List<TestResult> results = new ArrayList<>();
            String sql = "SELECT id, patient_id, test_name, result_value, reference_range FROM test_results WHERE patient_id = ?";
            
            try (Connection conn = DBHelper.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setInt(1, patientId);
                ResultSet rs = pstmt.executeQuery();

                while (rs.next()) {
                    results.add(new TestResult(
                        rs.getInt("id"),
                        rs.getInt("patient_id"),
                        rs.getString("test_name"),
                        rs.getString("result_value"),
                        rs.getString("reference_range")
                    ));
                }
            } catch (SQLException e) {
                System.err.println("Error fetching test results: " + e.getMessage());
            }
            return results;
        }
    }
    
    private static class ReportService {

        private final PatientDAO patientDAO;
        private final TestResultDAO testResultDAO;

        public ReportService() {
            this.patientDAO = new PatientDAO();
            this.testResultDAO = new TestResultDAO();
        }


        public String generateReport(int patientId) {
            Patient patient = patientDAO.getPatientById(patientId);
            
            if (patient == null) {
                return "ERROR: Patient with ID " + patientId + " not found.";
            }

            List<TestResult> results = testResultDAO.getResultsByPatientId(patientId);

            StringBuilder report = new StringBuilder();
            report.append("               MEDICAL DIAGNOSTIC REPORT\n");
            report.append("PATIENT DETAILS:\n");
            report.append(String.format("  ID: %d\n", patient.getId()));
            report.append(String.format("  Name: %s\n", patient.getName()));
            report.append(String.format("  Age/Gender: %d / %s\n", patient.getAge(), patient.getGender()));
            report.append(String.format("  Admission Date: %s\n", patient.getAdmissionDate()));

            if (results.isEmpty()) {
                report.append("No test results found for this patient.\n");
            } else {
                report.append("TEST RESULTS:\n");
                for (TestResult result : results) {
                    report.append("  - ").append(result.getTestName());
                    report.append(String.format(" | Result: %s", result.getResultValue()));
                    report.append(String.format(" | Ref: %s\n", result.getReferenceRange()));
                }
            }
            
            report.append("Report generated on: ").append(java.time.LocalDateTime.now()).append("\n");

            return report.toString();
        }
    }

    private static class ReportServer implements Runnable {
        public static final int PORT = SERVER_PORT;
        private final ReportService reportService = new ReportService();

        @Override
        public void run() {
            try (ServerSocket serverSocket = new ServerSocket(PORT)) {
                System.out.println("Server started. Listening on port " + PORT + "...");

                while (!Thread.currentThread().isInterrupted()) {
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("Client connected from " + clientSocket.getInetAddress());

                    new Thread(new ClientHandler(clientSocket)).start();
                }
            } catch (IOException e) {
                System.err.println("Server error: " + e.getMessage());
            }
        }

        private class ClientHandler implements Runnable {
            private final Socket clientSocket;

            public ClientHandler(Socket socket) {
                this.clientSocket = socket;
            }

            @Override
            public void run() {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                     PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true)) {

                    String patientIdStr = in.readLine();
                    
                    if (patientIdStr != null) {
                        System.out.println("Received request for Patient ID: " + patientIdStr);
                        try {
                            int patientId = Integer.parseInt(patientIdStr.trim());
                            String report = reportService.generateReport(patientId);
                            
                            // Send the full report back to the client
                            out.println(report);
                            
                        } catch (NumberFormatException e) {
                            out.println("ERROR: Invalid patient ID format.");
                        }
                    }

                } catch (IOException e) {
                    System.err.println("Error handling client: " + e.getMessage());
                } finally {
                    try {
                        clientSocket.close();
                        System.out.println("Client disconnected.");
                    } catch (IOException e) {
                        // Ignore
                    }
                }
            }
        }
    }

    private static class ReportUI extends JFrame {

        private final JTextField idField;
        private final JTextArea reportArea;
        private final JButton generateButton;
        private final int SERVER_PORT;

        public ReportUI(int serverPort) {
            this.SERVER_PORT = serverPort;
            setTitle("Medical Report Generator Client");
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setSize(800, 600);
            setLocationRelativeTo(null); // Center the window
            setLayout(new BorderLayout(10, 10));

            JPanel inputPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
            idField = new JTextField(10);
            generateButton = new JButton("Generate Report (via Server)");
            
            inputPanel.add(new JLabel("Enter Patient ID (e.g., 101, 102):"));
            inputPanel.add(idField);
            inputPanel.add(generateButton);

            reportArea = new JTextArea("Enter a Patient ID and click 'Generate Report' to connect to the server.", 20, 50);
            reportArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
            reportArea.setEditable(false);
            JScrollPane scrollPane = new JScrollPane(reportArea);

            add(inputPanel, BorderLayout.NORTH);
            add(scrollPane, BorderLayout.CENTER);
            
            generateButton.addActionListener(e -> generateReport());
        }

        private void generateReport() {
            final String patientIdStr = idField.getText().trim();
            if (patientIdStr.isEmpty()) {
                reportArea.setText("Please enter a Patient ID.");
                return;
            }

            reportArea.setText("Connecting to server on port " + SERVER_PORT + "...");
            generateButton.setEnabled(false);
            new Thread(() -> {
                String report = "";
                try (Socket socket = new Socket("localhost", SERVER_PORT);
                     PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                     BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

                    out.println(patientIdStr);

                    StringBuilder sb = new StringBuilder();
                    String line;
                    
                   while ((line = in.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    
                    report = sb.toString();

                } catch (IOException ex) {
                    report = "CONNECTION ERROR:\nCould not connect to the Report Server on port " + SERVER_PORT + ".\n" +
                             "Please ensure ReportServer is running and port " + SERVER_PORT + " is available.\n" +
                             "Details: " + ex.getMessage();
                } finally {
                    final String finalReport = report;
                    SwingUtilities.invokeLater(() -> {
                        reportArea.setText(finalReport);
                        generateButton.setEnabled(true);
                    });
                }
            }).start();
        }
        
        public static void createAndShowGUI(int port) {
            ReportUI frame = new ReportUI(port);
            frame.setVisible(true);
        }
    }
}
