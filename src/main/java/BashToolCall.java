import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class BashToolCall {
    public static String execBash(String command) throws IOException, InterruptedException {
        try{
            ProcessBuilder processBuilder = new ProcessBuilder("sh", "-c", command);
            Process process = processBuilder.start();

            ByteArrayOutputStream stdOut = new ByteArrayOutputStream();
            ByteArrayOutputStream stdErr = new ByteArrayOutputStream();

            Thread stdOutThread = new Thread(() -> copyStream(process.getInputStream(), stdOut));
            Thread stdErrThread = new Thread(() -> copyStream(process.getErrorStream(), stdErr));

            stdOutThread.start();
            stdErrThread.start();

            int exitCode = process.waitFor();

            stdOutThread.join();
            stdErrThread.join();

            String stdoutText = stdOut.toString(StandardCharsets.UTF_8);
            String stderrText = stdErr.toString(StandardCharsets.UTF_8);

            return "{"
                    + "\"ok\":" + (exitCode == 0) + ","
                    + "\"exit_code\":" + exitCode + ","
                    + "\"stdout\":\"" + escapeJson(stdoutText) + "\","
                    + "\"stderr\":\"" + escapeJson(stderrText) + "\""
                    + "}";
        }catch (Exception e){
            return "{"
                    + "\"ok\":false,"
                    + "\"error\":\"" + escapeJson(e.getMessage()) + "\""
                    + "}";
        }

    }
    private static void copyStream(InputStream inputStream, ByteArrayOutputStream outputStream) {
        try {
            inputStream.transferTo(outputStream);
        } catch (Exception e) {
            throw new RuntimeException(e);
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
