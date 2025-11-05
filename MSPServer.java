import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MSPServer {
    private static final int CLIENT_PORT = 8888;
    private static final int WORKER_PORT = 8889;
    private ServerSocket clientServerSocket;
    private ServerSocket workerServerSocket;
    private Map<String, String> users; // email -> password
    private Map<String, Job> jobs; // jobId -> Job
    private List<Worker> workers;
    private ExecutorService executorService;

    public MSPServer() {
        users = new ConcurrentHashMap<>();
        jobs = new ConcurrentHashMap<>();
        workers = new ArrayList<>();
        executorService = Executors.newCachedThreadPool();
    }

    public void start() {
        try {
            clientServerSocket = new ServerSocket(CLIENT_PORT);
            workerServerSocket = new ServerSocket(WORKER_PORT);
            
            System.out.println("Server listening on port " + CLIENT_PORT + " for clients...");
            System.out.println("Server listening on port " + WORKER_PORT + " for workers...");

            // Start accepting clients
            new Thread(() -> {
                while (true) {
                    try {
                        Socket clientSocket = clientServerSocket.accept();
                        System.out.println("New client connected: " + clientSocket.getInetAddress());
                        executorService.execute(new ClientHandler(clientSocket));
                    } catch (IOException e) {
                        System.out.println("Error accepting client connection: " + e.getMessage());
                    }
                }
            }).start();

            // Start accepting workers
            new Thread(() -> {
                while (true) {
                    try {
                        Socket workerSocket = workerServerSocket.accept();
                        System.out.println("New worker connected: " + workerSocket.getInetAddress());
                        Worker worker = new Worker(workerSocket);
                        workers.add(worker);
                        executorService.execute(new WorkerHandler(workerSocket));
                    } catch (IOException e) {
                        System.out.println("Error accepting worker connection: " + e.getMessage());
                    }
                }
            }).start();

        } catch (IOException e) {
            System.out.println("Error starting server: " + e.getMessage());
        }
    }

    private class ClientHandler implements Runnable {
        private Socket clientSocket;
        private BufferedReader in;
        private PrintWriter out;
        private String currentUser;

        public ClientHandler(Socket socket) {
            this.clientSocket = socket;
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);
            } catch (IOException e) {
                System.out.println("Error setting up client handler: " + e.getMessage());
            }
        }

        @Override
        public void run() {
            try {
                String command;
                while ((command = in.readLine()) != null) {
                    switch (command.toUpperCase()) {
                        case "REGISTER":
                            handleRegister();
                            break;
                        case "LOGIN":
                            handleLogin();
                            break;
                        case "SUBMIT_JOB":
                            handleSubmitJob();
                            break;
                        case "CHECK_STATUS":
                            handleCheckStatus();
                            break;
                        case "CANCEL_JOB":
                            handleCancelJob();
                            break;
                        case "GET_BILL":
                            handleGetBill();
                            break;
                        default:
                            out.println("UNKNOWN_COMMAND");
                    }
                }
            } catch (IOException e) {
                System.out.println("Client disconnected: " + e.getMessage());
            } finally {
                try {
                    clientSocket.close();
                } catch (IOException e) {
                    System.out.println("Error closing client socket: " + e.getMessage());
                }
            }
        }

        private void handleRegister() throws IOException {
            String email = in.readLine();
            if (email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                String password = UUID.randomUUID().toString().substring(0, 8);
                users.put(email, password);
                out.println("VALID_EMAIL");
                out.println("Password: " + password);
            } else {
                out.println("INVALID_EMAIL");
            }
        }

        private void handleLogin() throws IOException {
            String email = in.readLine();
            System.out.println("Login attempt for email: " + email);
            
            if (users.containsKey(email)) {
                System.out.println("Email found, requesting password");
                out.println("EMAIL_FOUND");
                String password = in.readLine();
                System.out.println("Password received");
                
                if (users.get(email).equals(password)) {
                    currentUser = email;
                    System.out.println("Login successful for: " + email);
                    out.println("LOGIN_SUCCESS");
                } else {
                    System.out.println("Login failed: Incorrect password for: " + email);
                    out.println("LOGIN_FAILED");
                }
            } else {
                System.out.println("Login failed: Email not found: " + email);
                out.println("EMAIL_NOT_FOUND");
            }
        }

        private void handleSubmitJob() throws IOException {
            if (currentUser == null) {
                out.println("NOT_LOGGED_IN");
                return;
            }

            String pythonPath = in.readLine();
            String dataFolder = in.readLine();
            String outputFolder = in.readLine();

            String jobId = UUID.randomUUID().toString();
            Job job = new Job(jobId, pythonPath, dataFolder, outputFolder);
            jobs.put(jobId, job);

            // Assign job to available worker
            Worker availableWorker = findAvailableWorker();
            if (availableWorker != null) {
                availableWorker.setCurrentJob(job);
                job.setStatus("PROCESSING");
                job.setStartTime(java.time.LocalDateTime.now());
                job.setAssignedWorkerId(availableWorker.getWorkerId());
                
                // Send job to worker
                PrintWriter workerOut = new PrintWriter(availableWorker.getSocket().getOutputStream(), true);
                workerOut.println("PROCESS_JOB");
                workerOut.println(jobId);
                workerOut.println(pythonPath);
                workerOut.println(dataFolder);
                workerOut.println(outputFolder);
                
                out.println("JOB_SUBMITTED");
                out.println("Request ID: " + jobId);
            } else {
                out.println("NO_WORKERS_AVAILABLE");
            }
        }

        private void handleCheckStatus() throws IOException {
            String jobId = in.readLine();
            Job job = jobs.get(jobId);
            
            if (job != null) {
                out.println("JOB_FOUND");
                out.println(job.getStatus());
            } else {
                out.println("JOB_NOT_FOUND");
            }
        }

        private void handleCancelJob() throws IOException {
            String jobId = in.readLine();
            Job job = jobs.get(jobId);
            
            if (job != null && "PROCESSING".equals(job.getStatus())) {
                job.setStatus("CANCELLED");
                job.setEndTime(java.time.LocalDateTime.now());
                out.println("JOB_CANCELLED");
            } else {
                out.println("JOB_NOT_FOUND");
            }
        }

        private void handleGetBill() throws IOException {
            String jobId = in.readLine();
            Job job = jobs.get(jobId);
            
            if (job != null) {
                out.println("BILL_INFO");
                out.println("Job ID: " + job.getJobId());
                out.println("Start Time: " + job.getStartTime());
                out.println("End Time: " + job.getEndTime());
                out.println("Cost: $" + job.calculateCost());
            } else {
                out.println("JOB_NOT_FOUND");
            }
        }

        private Worker findAvailableWorker() {
            for (Worker worker : workers) {
                if (worker.isAvailable()) {
                    return worker;
                }
            }
            return null;
        }
    }

    private class WorkerHandler implements Runnable {
        private Socket workerSocket;
        private BufferedReader in;
        private PrintWriter out;
        private Worker worker;

        public WorkerHandler(Socket socket) {
            this.workerSocket = socket;
            try {
                this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                this.out = new PrintWriter(socket.getOutputStream(), true);
            } catch (IOException e) {
                System.out.println("Error setting up worker handler: " + e.getMessage());
            }
        }

        @Override
        public void run() {
            try {
                String command;
                while ((command = in.readLine()) != null) {
                    switch (command.toUpperCase()) {
                        case "JOB_COMPLETE":
                            handleJobCompletion();
                            break;
                        default:
                            System.out.println("Unknown command from worker: " + command);
                    }
                }
            } catch (IOException e) {
                System.out.println("Worker disconnected: " + e.getMessage());
            } finally {
                try {
                    workerSocket.close();
                } catch (IOException e) {
                    System.out.println("Error closing worker socket: " + e.getMessage());
                }
            }
        }

        private void handleJobCompletion() throws IOException {
            String workerId = in.readLine();
            String jobId = in.readLine();
            boolean success = Boolean.parseBoolean(in.readLine());

            Job job = jobs.get(jobId);
            if (job != null) {
                job.setStatus(success ? "COMPLETED" : "FAILED");
                job.setEndTime(java.time.LocalDateTime.now());
                
                // Find and update worker status
                for (Worker w : workers) {
                    if (w.getWorkerId().equals(workerId)) {
                        w.setAvailable(true);
                        w.setCurrentJob(null);
                        break;
                    }
                }
            }
        }
    }

    public static void main(String[] args) {
        MSPServer server = new MSPServer();
        server.start();
    }
}