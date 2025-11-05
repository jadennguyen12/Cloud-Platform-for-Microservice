import java.io.*;
import java.net.Socket;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public class HandleClientThread implements Runnable {
    private static final ConcurrentLinkedQueue<Job> jobQueue = new ConcurrentLinkedQueue<>();
    private static final Map<String, String> userMap = new ConcurrentHashMap<>();
    private static final Map<String, Job> submittedJobs = new ConcurrentHashMap<>();

    private Socket socket;

    public HandleClientThread(Socket socket) {
        this.socket = socket;
        //Should make more socket 
    }

    @Override
    public void run() {
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
        ) {
            String action;
            while ((action = in.readLine()) != null) {
                if ("REGISTER".equalsIgnoreCase(action)) {
                    AuthHandler.handleRegister(in, out, userMap);
                } else if ("LOGIN".equalsIgnoreCase(action)) {
                    AuthHandler.handleLogin(in, out, userMap);
                } else if ("PROCESS".equalsIgnoreCase(action)){
                    processData(in, out);
                } else if ("CHECK_STATUS".equalsIgnoreCase(action)){
                    checkStatus(in, out);
                }

                
                else {
                    out.println("UNKNOWN_COMMAND");
                }

            }
        } catch (IOException e) {
            System.out.println("Client disconnected or error: " + e.getMessage());
        }
    }


    private void processData(BufferedReader in, PrintWriter out) throws IOException {
        String requestId = UUID.randomUUID().toString().substring(0, 10);
        String pythonPath = in.readLine();
        String dataFolder = in.readLine();
        String outputFolder = in.readLine();
        

        Job job = new Job(pythonPath, dataFolder, outputFolder);
        jobQueue.add(job);
        submittedJobs.put(requestId, job);
        System.out.println("Job enqueued: " + requestId);
        out.println("Your requestID is: " + requestId);
        out.println("SUCCESS_SUBMIT");

    }

    private void checkStatus(BufferedReader in, PrintWriter out) throws IOException
    {
        out.println("ENTER_REQUEST_ID");
        String requestID = in.readLine();

        Job job = submittedJobs.get(requestID);
        if(job != null){
            out.println("Request ID found:");
            out.println("Python script: " + job.getPythonPath());
            out.println("Data folder: " + job.getDataFolder());
            out.println("Output folder: " + job.getOutputFolder());
        }
        else{
            out.println("Request ID not found.");
        }

        out.println(("COMPLETED_CHECKING"));
    }


}
