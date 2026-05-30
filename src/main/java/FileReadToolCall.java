import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;


public class FileReadToolCall {
    public static byte[] readFileBytes(String filePath) throws IOException {
        return Files.readAllBytes(Path.of(filePath));
    }
    public static String readFile(String filePath) throws IOException {
        Path cwd = Paths.get("").toAbsolutePath();

        return Files.readString(cwd.resolve(filePath).toAbsolutePath());
    }
    public static String writeFile(String filePath, String content) {
        try {
            Path path = Path.of(filePath);

            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.writeString(path, content);

            return "{\"ok\":true,\"file_path\":\"" + escapeJson(filePath) + "\",\"message\":\"File written successfully\"}";
        } catch (Exception e) {
            return "{\"ok\":false,\"file_path\":\"" + escapeJson(filePath) + "\",\"error\":\"" + escapeJson(e.getMessage()) + "\"}";
        }
    }
    private static String escapeJson(String s) {
        return s
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
