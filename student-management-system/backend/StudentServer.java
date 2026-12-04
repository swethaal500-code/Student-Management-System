import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Student Management System - backend.
 * Uses only the JDK (no libraries). Provides a REST API and serves the frontend folder.
 *
 *   GET    /api/students        list all
 *   GET    /api/students/{id}   get one
 *   POST   /api/students        create
 *   PUT    /api/students/{id}   update
 *   DELETE /api/students/{id}   delete
 *
 * Data is stored in memory (it resets when the server stops).
 */
public class StudentServer {

    static final String[] FIELDS = {"name", "email", "phone", "course", "year", "gpa"};
    static final Map<Integer, Map<String, String>> students = new LinkedHashMap<>();
    static int nextId = 1;
    static Path frontendDir;

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        frontendDir = Paths.get("frontend").toAbsolutePath();

        seed("Aarav Kumar", "aarav@example.com", "9876543210", "Computer Science", "2", "8.6");
        seed("Meera Nair", "meera@example.com", "9123456780", "Electronics", "3", "9.1");
        seed("Rahul Sharma", "rahul@example.com", "9988776655", "Mechanical", "1", "7.4");

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/students", StudentServer::handleApi);
        server.createContext("/", StudentServer::handleStatic);
        server.start();
        System.out.println("Student Management System running at http://localhost:" + port);
    }

    static synchronized void seed(String name, String email, String phone, String course, String year, String gpa) {
        Map<String, String> s = new LinkedHashMap<>();
        s.put("name", name); s.put("email", email); s.put("phone", phone);
        s.put("course", course); s.put("year", year); s.put("gpa", gpa);
        s.put("id", String.valueOf(nextId));
        students.put(nextId++, s);
    }

    // ---------- API ----------
    static void handleApi(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            if (method.equals("OPTIONS")) { send(ex, 204, ""); return; }

            String path = ex.getRequestURI().getPath();
            String rest = path.substring("/api/students".length());
            if (rest.startsWith("/")) rest = rest.substring(1);
            Integer id = null;
            if (!rest.isEmpty()) {
                try { id = Integer.parseInt(rest); }
                catch (NumberFormatException e) { error(ex, 400, "Invalid id"); return; }
            }

            switch (method) {
                case "GET":
                    if (id == null) { send(ex, 200, listJson()); return; }
                    synchronized (StudentServer.class) {
                        Map<String, String> s = students.get(id);
                        if (s == null) { error(ex, 404, "Student not found"); return; }
                        send(ex, 200, toJson(s));
                    }
                    return;
                case "POST": {
                    if (id != null) { error(ex, 405, "Use POST on /api/students"); return; }
                    Map<String, String> data = parseBody(ex);
                    String err = validate(data);
                    if (err != null) { error(ex, 400, err); return; }
                    synchronized (StudentServer.class) {
                        data.put("id", String.valueOf(nextId));
                        students.put(nextId++, data);
                        send(ex, 201, toJson(data));
                    }
                    return;
                }
                case "PUT": {
                    if (id == null) { error(ex, 400, "Id required"); return; }
                    Map<String, String> data = parseBody(ex);
                    String err = validate(data);
                    if (err != null) { error(ex, 400, err); return; }
                    synchronized (StudentServer.class) {
                        if (!students.containsKey(id)) { error(ex, 404, "Student not found"); return; }
                        data.put("id", String.valueOf(id));
                        students.put(id, data);
                        send(ex, 200, toJson(data));
                    }
                    return;
                }
                case "DELETE":
                    if (id == null) { error(ex, 400, "Id required"); return; }
                    synchronized (StudentServer.class) {
                        if (students.remove(id) == null) { error(ex, 404, "Student not found"); return; }
                    }
                    send(ex, 200, "{\"deleted\":true}");
                    return;
                default:
                    error(ex, 405, "Method not allowed");
            }
        } catch (Exception e) {
            error(ex, 500, "Server error");
        }
    }

    static String validate(Map<String, String> d) {
        if (d.get("name").trim().isEmpty()) return "Name is required";
        String email = d.get("email").trim();
        if (email.isEmpty() || !email.contains("@")) return "A valid email is required";
        if (d.get("course").trim().isEmpty()) return "Course is required";
        return null;
    }

    // ---------- Static files ----------
    static void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        Path file = frontendDir.resolve(path.substring(1)).normalize();
        if (!file.startsWith(frontendDir) || !Files.isRegularFile(file)) {
            byte[] msg = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, msg.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(msg); }
            return;
        }
        String name = file.getFileName().toString();
        String type = name.endsWith(".html") ? "text/html; charset=utf-8"
                : name.endsWith(".css") ? "text/css; charset=utf-8"
                : name.endsWith(".js") ? "application/javascript; charset=utf-8"
                : "application/octet-stream";
        byte[] bytes = Files.readAllBytes(file);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    // ---------- Helpers ----------
    static Map<String, String> parseBody(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> data = new LinkedHashMap<>();
        for (String f : FIELDS) {
            Matcher m = Pattern.compile("\"" + f + "\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([-0-9.]+))").matcher(body);
            String v = "";
            if (m.find()) v = m.group(1) != null ? unescape(m.group(1)) : m.group(2);
            data.put(f, v);
        }
        return data;
    }

    static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\").replace("\\n", " ").replace("\\t", " ");
    }

    static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ").replace("\t", " ");
    }

    static String toJson(Map<String, String> s) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : s.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append("\"").append(e.getKey()).append("\":\"").append(esc(e.getValue())).append("\"");
        }
        return sb.append("}").toString();
    }

    static synchronized String listJson() {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Map<String, String> s : students.values()) {
            if (!first) sb.append(",");
            first = false;
            sb.append(toJson(s));
        }
        return sb.append("]").toString();
    }

    static void error(HttpExchange ex, int code, String msg) throws IOException {
        send(ex, code, "{\"error\":\"" + esc(msg) + "\"}");
    }

    static void send(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if (code == 204) { ex.sendResponseHeaders(204, -1); ex.close(); return; }
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }
}
