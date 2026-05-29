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
}
