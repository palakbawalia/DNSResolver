import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.CopyOnWriteArrayList;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DNSResolver {

    private static PrintWriter logWriter;
    private static final DateTimeFormatter formatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Thread-safe lists for alerts
    private static CopyOnWriteArrayList<String> slowAlerts = new CopyOnWriteArrayList<>();
    private static CopyOnWriteArrayList<String> failedAlerts = new CopyOnWriteArrayList<>();

    public static void resolveURL(String domain) {
        try {
            long startTime = System.currentTimeMillis();
            InetAddress address = InetAddress.getByName(domain);
            long resolutionTime = System.currentTimeMillis() - startTime;

            String status;
            if (resolutionTime < 100) {
                status = "FAST";
            } else if (resolutionTime < 500) {
                status = "MODERATE";
            } else {
                status = "SLOW";
                slowAlerts.add(domain + " (" + resolutionTime + "ms)");
            }

            String timestamp = LocalDateTime.now().format(formatter);
            String result = "[" + status + "] " + domain +
                           " -> " + address.getHostAddress() +
                           " | " + resolutionTime + "ms" +
                           " | " + timestamp;

            synchronized (DNSResolver.class) {
                System.out.println(result);
                logWriter.println(result);
            }

        } catch (Exception e) {
            String timestamp = LocalDateTime.now().format(formatter);
            String result = "[FAILED] " + domain +
                           " | " + e.getMessage() +
                           " | " + timestamp;

            failedAlerts.add(domain + " (No such host)");

            synchronized (DNSResolver.class) {
                System.out.println(result);
                logWriter.println(result);
            }
        }
    }

    private static void printAlertSummary() {
        System.out.println("\n========== ALERT SUMMARY ==========");
        logWriter.println("\n========== ALERT SUMMARY ==========");

        if (failedAlerts.isEmpty() && slowAlerts.isEmpty()) {
            String msg = "All domains resolved successfully. No alerts.";
            System.out.println(msg);
            logWriter.println(msg);
        }

        if (!failedAlerts.isEmpty()) {
            System.out.println("FAILED (" + failedAlerts.size() + " domains):");
            logWriter.println("FAILED (" + failedAlerts.size() + " domains):");
            for (String alert : failedAlerts) {
                System.out.println("   -> " + alert);
                logWriter.println("   -> " + alert);
            }
        }

        if (!slowAlerts.isEmpty()) {
            System.out.println("SLOW (" + slowAlerts.size() + " domains):");
            logWriter.println("SLOW (" + slowAlerts.size() + " domains):");
            for (String alert : slowAlerts) {
                System.out.println("   -> " + alert);
                logWriter.println("   -> " + alert);
            }
        }

        System.out.println("====================================");
        logWriter.println("====================================");
    }

    public static void main(String[] args) throws Exception {
        String[] domains = {
            "www.google.com",
            "www.github.com",
            "www.akamai.com",
            "www.cloudflare.com",
            "www.amazon.com",
            "www.netflix.com",
            "www.microsoft.com",
            "www.stackoverflow.com",
            "www.wikipedia.org",
            "www.invalid-fake-domain-123.com"
        };

        // Create log file
        logWriter = new PrintWriter(new FileWriter("dns_log.txt", true));

        String timestamp = LocalDateTime.now().format(formatter);
        String header = "\n=== DNS Resolution Run: " + timestamp + " ===";
        System.out.println(header);
        logWriter.println(header);

        ExecutorService executor = Executors.newFixedThreadPool(10);

        for (String domain : domains) {
            executor.submit(() -> resolveURL(domain));
        }

        executor.shutdown();
        while (!executor.isTerminated()) {
            Thread.sleep(100);
        }

        printAlertSummary();

        System.out.println("\nResults saved to dns_log.txt");
        logWriter.println("Results saved to dns_log.txt");
        logWriter.close();
    }
}