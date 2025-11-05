import java.io.*;
import java.net.Socket;
import java.util.Scanner;

public class Client {
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 8888;
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private Scanner scanner;
    private String currentUser;

    public Client() {
        scanner = new Scanner(System.in);
    }

    public static void main(String[] args) {
        Client client = new Client();
        client.start();
    }

    private void start() {
        try {
            connectToServer();
            showMenu();
        } catch (IOException e) {
            System.out.println("Error: " + e.getMessage());
        } finally {
            closeConnection();
        }
    }

    private void connectToServer() throws IOException {
        try {
            socket = new Socket(SERVER_HOST, SERVER_PORT);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);
            System.out.println("Connected to server. Please login or register.");
        } catch (IOException e) {
            System.out.println("Failed to connect to server: " + e.getMessage());
            throw e;
        }
    }

    private void closeConnection() {
        try {
            if (socket != null) socket.close();
            if (in != null) in.close();
            if (out != null) out.close();
            if (scanner != null) scanner.close();
        } catch (IOException e) {
            System.out.println("Error closing connections: " + e.getMessage());
        }
    }

    private void showMenu() throws IOException {
        while (true) {
            System.out.println("\n=== MSP Client Menu ===");
            System.out.println("1. Register");
            System.out.println("2. Login");
            System.out.println("3. Submit Job");
            System.out.println("4. Check Job Status");
            System.out.println("5. Cancel Job");
            System.out.println("6. Get Bill");
            System.out.println("7. Exit");
            System.out.print("Choose an option: ");

            String choice = scanner.nextLine().trim();
            try {
                switch (choice) {
                    case "1":
                        register();
                        break;
                    case "2":
                        login();
                        break;
                    case "3":
                        if (currentUser == null) {
                            System.out.println("Please login first!");
                            break;
                        }
                        submitJob();
                        break;
                    case "4":
                        if (currentUser == null) {
                            System.out.println("Please login first!");
                            break;
                        }
                        checkStatus();
                        break;
                    case "5":
                        if (currentUser == null) {
                            System.out.println("Please login first!");
                            break;
                        }
                        cancelJob();
                        break;
                    case "6":
                        if (currentUser == null) {
                            System.out.println("Please login first!");
                            break;
                        }
                        getBill();
                        break;
                    case "7":
                        System.out.println("Goodbye!");
                        return;
                    default:
                        System.out.println("Invalid option. Please try again.");
                }
            } catch (IOException e) {
                System.out.println("Error: " + e.getMessage());
                if (!socket.isConnected()) {
                    System.out.println("Lost connection to server. Exiting...");
                    return;
                }
            }
        }
    }

    private void register() throws IOException {
        System.out.print("Enter email: ");
        String email = scanner.nextLine().trim();
        
        out.println("REGISTER");
        out.println(email);
        
        String response = in.readLine();
        if ("VALID_EMAIL".equals(response)) {
            String password = in.readLine().split(": ")[1];
            System.out.println("Registration successful!");
            System.out.println("Your password is: " + password);
        } else {
            System.out.println("Registration failed: Invalid email");
        }
    }

    private void login() throws IOException {
        System.out.print("Enter email: ");
        String email = scanner.nextLine().trim();
        
        out.println("LOGIN");
        out.println(email);
        
        String response = in.readLine();
        System.out.println("Server response: " + response); // Debug line
        
        if ("EMAIL_FOUND".equals(response)) {
            System.out.print("Enter password: ");
            String password = scanner.nextLine().trim();
            out.println(password);
            
            response = in.readLine();
            System.out.println("Server response: " + response); // Debug line
            
            if ("LOGIN_SUCCESS".equals(response)) {
                currentUser = email;
                System.out.println("Login successful!");
            } else if ("LOGIN_FAILED".equals(response)) {
                System.out.println("Login failed: Incorrect password");
            } else {
                System.out.println("Login failed: Unexpected response from server");
            }
        } else if ("EMAIL_NOT_FOUND".equals(response)) {
            System.out.println("Login failed: Email not found");
        } else {
            System.out.println("Login failed: Unexpected response from server");
        }
    }

    private void submitJob() throws IOException {
        System.out.print("Enter Python script path (e.g., C:/path/to/script.py): ");
        String pythonPath = scanner.nextLine().trim();
        
        // Verify Python script exists
        File pythonFile = new File(pythonPath);
        if (!pythonFile.exists()) {
            System.out.println("Error: Python script not found at: " + pythonPath);
            return;
        }
        
        System.out.print("Enter data folder path (e.g., C:/path/to/data): ");
        String dataFolder = scanner.nextLine().trim();
        
        // Verify data folder exists
        File dataDir = new File(dataFolder);
        if (!dataDir.exists() || !dataDir.isDirectory()) {
            System.out.println("Error: Data folder not found at: " + dataFolder);
            return;
        }
        
        System.out.print("Enter output folder path (e.g., C:/path/to/output): ");
        String outputFolder = scanner.nextLine().trim();
        
        // Create output folder if it doesn't exist
        File outputDir = new File(outputFolder);
        if (!outputDir.exists()) {
            outputDir.mkdirs();
        }
        
        System.out.println("\nSubmitting job with:");
        System.out.println("Python script: " + pythonPath);
        System.out.println("Data folder: " + dataFolder);
        System.out.println("Output folder: " + outputFolder);
        
        out.println("SUBMIT_JOB");
        out.println(pythonPath);
        out.println(dataFolder);
        out.println(outputFolder);
        
        String response = in.readLine();
        if ("JOB_SUBMITTED".equals(response)) {
            String requestId = in.readLine().split(": ")[1];
            System.out.println("\nJob submitted successfully!");
            System.out.println("Request ID: " + requestId);
            System.out.println("You can check the job status using this ID.");
        } else if ("NO_WORKERS_AVAILABLE".equals(response)) {
            System.out.println("\nNo workers available at the moment. Please try again later.");
        } else {
            System.out.println("\nJob submission failed");
        }
    }

    private void checkStatus() throws IOException {
        System.out.print("Enter request ID: ");
        String requestId = scanner.nextLine().trim();
        
        out.println("CHECK_STATUS");
        out.println(requestId);
        
        String response = in.readLine();
        if ("JOB_FOUND".equals(response)) {
            String status = in.readLine();
            System.out.println("Job status: " + status);
        } else {
            System.out.println("Job not found");
        }
    }

    private void cancelJob() throws IOException {
        System.out.print("Enter request ID: ");
        String requestId = scanner.nextLine().trim();
        
        out.println("CANCEL_JOB");
        out.println(requestId);
        
        String response = in.readLine();
        if ("JOB_CANCELLED".equals(response)) {
            System.out.println("Job cancelled successfully");
        } else {
            System.out.println("Failed to cancel job");
        }
    }

    private void getBill() throws IOException {
        System.out.print("Enter request ID: ");
        String requestId = scanner.nextLine().trim();
        
        out.println("GET_BILL");
        out.println(requestId);
        
        String response = in.readLine();
        if ("BILL_INFO".equals(response)) {
            System.out.println("\nBill Information:");
            System.out.println(in.readLine()); // Job ID
            System.out.println(in.readLine()); // Start Time
            System.out.println(in.readLine()); // End Time
            System.out.println(in.readLine()); // Cost
        } else {
            System.out.println("Bill information not found");
        }
    }
}