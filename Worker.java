import java.io.*;
import java.net.Socket;
import java.util.UUID;

public class Worker implements Runnable {
    private final String workerId;
    private final Socket socket;
    private boolean available;
    private Job currentJob;
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 8889;
    private BufferedReader in;
    private PrintWriter out;

    public Worker(Socket socket) {
        this.workerId = "Worker-" + UUID.randomUUID().toString().substring(0, 8);
        this.socket = socket;
        this.available = true;
        try {
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.out = new PrintWriter(socket.getOutputStream(), true);
        } catch (IOException e) {
            System.out.println("Error setting up worker streams: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        try {
            System.out.println("Connecting to server at " + SERVER_HOST + ":" + SERVER_PORT);
            Socket socket = new Socket(SERVER_HOST, SERVER_PORT);
            System.out.println("Connected to server successfully!");
            
            Worker worker = new Worker(socket);
            new Thread(worker).start();
            
        } catch (IOException e) {
            System.out.println("Failed to connect to server: " + e.getMessage());
        }
    }

    @Override
    public void run() {
        try {
            String command;
            while ((command = in.readLine()) != null) {
                System.out.println("Received command: " + command);
                switch (command.toUpperCase()) {
                    case "PROCESS_JOB":
                        processJob();
                        break;
                    case "CANCEL_JOB":
                        cancelCurrentJob();
                        break;
                    default:
                        System.out.println("Unknown command received: " + command);
                }
            }
        } catch (IOException e) {
            System.out.println("Worker " + workerId + " disconnected: " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                System.out.println("Error closing worker socket: " + e.getMessage());
            }
        }
    }

    private void processJob() throws IOException {
        try {
            String jobId = in.readLine();
            String pythonPath = in.readLine();
            String dataFolder = in.readLine();
            String outputFolder = in.readLine();

            System.out.println("\nProcessing job " + jobId);
            System.out.println("Python script: " + pythonPath);
            System.out.println("Data folder: " + dataFolder);
            System.out.println("Output folder: " + outputFolder);

            // Create output directory if it doesn't exist
            File outputDir = new File(outputFolder);
            if (!outputDir.exists()) {
                outputDir.mkdirs();
            }

            // Build and execute Python command
            ProcessBuilder processBuilder = new ProcessBuilder();
            processBuilder.command("python", pythonPath, "--input", dataFolder, "--output", outputFolder);
            
            // Redirect error stream to standard output
            processBuilder.redirectErrorStream(true);
            
            // Set working directory to the script's directory
            processBuilder.directory(new File(pythonPath).getParentFile());

            System.out.println("Starting Python process...");
            Process process = processBuilder.start();
            
            // Read and log process output
            BufferedReader processOutput = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            StringBuilder output = new StringBuilder();
            
            while ((line = processOutput.readLine()) != null) {
                System.out.println("Job " + jobId + " output: " + line);
                output.append(line).append("\n");
            }

            // Wait for the process to complete
            int exitCode = process.waitFor();
            boolean success = exitCode == 0;

            System.out.println("Python process completed with exit code: " + exitCode);
            
            // Save output to a file
            File outputFile = new File(outputFolder, "job_" + jobId + "_output.txt");
            try (PrintWriter writer = new PrintWriter(outputFile)) {
                writer.println("Job ID: " + jobId);
                writer.println("Exit Code: " + exitCode);
                writer.println("Output:");
                writer.println(output.toString());
            }

            // Notify server of job completion
            out.println("JOB_COMPLETE");
            out.println(workerId);
            out.println(jobId);
            out.println(success);

            // Mark worker as available again
            available = true;
            currentJob = null;

        } catch (Exception e) {
            System.out.println("Error processing job: " + e.getMessage());
            e.printStackTrace(); // Print full stack trace for debugging
            
            // Notify server of job failure
            out.println("JOB_COMPLETE");
            out.println(workerId);
            out.println("ERROR");
            out.println(false);
            
            // Mark worker as available again
            available = true;
            currentJob = null;
        }
    }

    private void cancelCurrentJob() {
        if (currentJob != null) {
            // Implement job cancellation logic here
            // This could involve killing the Python process
            currentJob = null;
            available = true;
        }
    }

    // Getters and setters
    public String getWorkerId() {
        return workerId;
    }

    public Socket getSocket() {
        return socket;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public Job getCurrentJob() {
        return currentJob;
    }

    public void setCurrentJob(Job currentJob) {
        this.currentJob = currentJob;
        this.available = false;
    }
}