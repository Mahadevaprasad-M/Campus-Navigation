import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;

public class NavigationServer {

    /*
     * -----------------------------------------------------------------
     * 1. SETTINGS
     * -----------------------------------------------------------------
     */

    // Default port for local development. If it is busy, we try 8081, etc.
    private static final int START_PORT = 8080;
    private static final int END_PORT = 8090;

    /*
     * -----------------------------------------------------------------
     * 2. MAIN METHOD (program starts here)
     * -----------------------------------------------------------------
     */
    public static void main(String[] args) {

        printHeader();

        // ---- Step 1: create the graph object ----
        CampusGraph graph = new CampusGraph();

        // ---- Step 2: find where the JSON files live ----
        String dataFolder = findDataFolder();
        if (dataFolder == null) {
            System.out.println();
            System.out.println("ERROR: Could not find locations.json anywhere.");
            System.out.println("Make sure backend/data/locations.json exists.");
            return;
        }

        // ---- Step 3: load the JSON files into the graph ----
        try {
            LocationLoader loader = new LocationLoader(graph, dataFolder);
            loader.loadAll();
        } catch (IOException e) {
            System.out.println();
            System.out.println("ERROR: Could not load campus data.");
            System.out.println("Reason: " + e.getMessage());
            return;
        }

        // ---- Step 4: find where the frontend folder lives ----
        // On Render, the frontend is usually hosted on GitHub Pages. 
        // So we just warn and continue — the API endpoints still work fine.
        String frontendFolder = findFrontendFolder();
        if (frontendFolder == null) {
            System.out.println();
            System.out.println("[!] frontend/ not found — static file serving disabled.");
            System.out.println("    This is normal when deploying the backend only.");
            System.out.println("    API endpoints will still work.");
        }

        // ---- Step 5: pick a port (Render Fix Applied) ----
        int port = -1;
        String renderPort = System.getenv("PORT");
        
        if (renderPort != null && !renderPort.isEmpty()) {
            // We are on Render (or a similar PaaS)
            try {
                port = Integer.parseInt(renderPort);
            } catch (NumberFormatException e) {
                System.out.println("ERROR: Invalid PORT environment variable.");
                return;
            }
        } else {
            // We are running locally
            port = pickFreePort(START_PORT, END_PORT);
        }

        if (port < 0) {
            System.out.println();
            System.out.println("ERROR: No free port found.");
            return;
        }

        // ---- Step 6: start the HTTP server ----
        HttpServer server;
        try {
            // Bind to 0.0.0.0 so Render can route external traffic to it
            server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);

            // Register the API handler
            server.createContext("/api/", new ApiHandler(graph));
            server.createContext("/api", new ApiHandler(graph));

            // Register static file handler only if frontend exists locally
            if (frontendFolder != null) {
                server.createContext("/", new StaticFileHandler(frontendFolder));
            } else {
                // Fallback for / — tells the client this is the API server.
                server.createContext("/", new com.sun.net.httpserver.HttpHandler() {
                    public void handle(com.sun.net.httpserver.HttpExchange ex) throws java.io.IOException {
                        String body = "Campus Navigation API is running.\n"
                                + "Try /api/health or /api/path?from=entrance&to=principal\n";
                        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                        ex.sendResponseHeaders(200, bytes.length);
                        java.io.OutputStream out = ex.getResponseBody();
                        out.write(bytes);
                        out.close();
                    }
                });
            }

            server.setExecutor(Executors.newFixedThreadPool(4));
            server.start();
        } catch (IOException e) {
            System.out.println();
            System.out.println("ERROR: Could not start server on port " + port);
            System.out.println("Reason: " + e.getMessage());
            return;
        }

        // ---- Step 7: print the startup banner ----
        printBanner(port, graph, frontendFolder, dataFolder);

        // ---- Step 8: handle Ctrl+C cleanly ----
        final HttpServer runningServer = server;
        Runtime.getRuntime().addShutdownHook(new Thread() {
            public void run() {
                System.out.println();
                System.out.println("[*] Shutting down server...");
                runningServer.stop(1);
                System.out.println("[*] Server stopped. Goodbye.");
            }
        });

        // ---- Step 9: keep the program running ----
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            // Ignore
        }
    }

    private static String findDataFolder() {
        String[] candidates = { "data", "backend/data", "../backend/data", "src/backend/data" };
        for (String candidate : candidates) {
            Path testFile = Paths.get(candidate, "locations.json");
            if (Files.exists(testFile)) {
                return candidate;
            }
        }
        return null;
    }

    private static String findFrontendFolder() {
        String[] candidates = { "frontend", "../frontend", "backend/frontend", "src/frontend" };
        for (String candidate : candidates) {
            Path testFile = Paths.get(candidate, "index.html");
            if (Files.exists(testFile)) {
                return candidate;
            }
        }
        return null;
    }

    private static int pickFreePort(int startPort, int endPort) {
        for (int port = startPort; port <= endPort; port++) {
            if (isPortFree(port)) return port;
        }
        return -1;
    }

    private static boolean isPortFree(int port) {
        java.net.ServerSocket testSocket = null;
        try {
            testSocket = new java.net.ServerSocket(port);
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            if (testSocket != null) {
                try { testSocket.close(); } catch (IOException e) { }
            }
        }
    }

    private static void printHeader() {
        System.out.println();
        System.out.println("=================================================");
        System.out.println("  CAMPUS NAVIGATION SYSTEM");
        System.out.println("  Government Engineering College, Chamarajanagar");
        System.out.println("=================================================");
        System.out.println();
    }

    private static void printBanner(int port, CampusGraph graph, String frontendFolder, String dataFolder) {
        String baseUrl = "http://localhost:" + port;
        System.out.println();
        System.out.println("-------------------------------------------------");
        System.out.println("  SERVER RUNNING");
        System.out.println("-------------------------------------------------");
        System.out.println("  Port         : " + port);
        System.out.println("  Nodes        : " + graph.getNodeCount());
        System.out.println("  Edges        : " + graph.getEdgeCount());
        System.out.println("  Data folder  : " + dataFolder);
        System.out.println("  Frontend     : " + (frontendFolder != null ? frontendFolder : "None (API only)"));
        System.out.println();
        System.out.println("  API ENDPOINTS:");
        System.out.println("    Health check : " + baseUrl + "/api/health");
        System.out.println("    All locations: " + baseUrl + "/api/locations");
        System.out.println("    Route        : " + baseUrl + "/api/path?from=entrance&to=principal");
        System.out.println();
    }
}
