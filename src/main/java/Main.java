import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.core.JsonValue;
import com.openai.models.FunctionDefinition;
import com.openai.models.FunctionParameters;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionMessageToolCall;
import com.openai.models.chat.completions.ChatCompletionTool;

import javax.swing.text.html.Option;
import java.io.IOException;
import java.util.*;

public class Main {
    public static void main(String[] args) throws IOException {
        if (args.length < 2 || !"-p".equals(args[0])) {
            System.err.println("Usage: program -p <prompt>");
            System.exit(1);
        }

        String prompt = args[1];
//        String prompt = "What is the content of apple.py? Print exact file contents without backticks.";

        String apiKey = System.getenv("OPENROUTER_API_KEY");
        String baseUrl = System.getenv("OPENROUTER_BASE_URL");
        if (baseUrl == null || baseUrl.isEmpty()) {
            baseUrl = "https://openrouter.ai/api/v1";
        }

        if (apiKey == null || apiKey.isEmpty()) {
            throw new RuntimeException("OPENROUTER_API_KEY is not set");
        }

        OpenAIClient client = OpenAIOkHttpClient.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .build();
        ChatCompletionTool readTool = ChatCompletionTool.builder()
                .type(JsonValue.from("function"))
                .function(FunctionDefinition.builder()
                        .name("Read")
                        .description("Read and return the contents of a file")
                        .parameters(FunctionParameters.builder()
                                .putAdditionalProperty("type", JsonValue.from("string"))
                                .putAdditionalProperty("properties", JsonValue.from(Map.of("file_path",
                                        Map.of("type",
                                                "string", "description",
                                                "The path to the file to read")
                                )))
                                .putAdditionalProperty("required", JsonValue.from(List.of("file_path")))
                                .build())
                        .build()
                ).build();
        ChatCompletion response = client.chat().completions().create(
                ChatCompletionCreateParams.builder()
                        .model("anthropic/claude-haiku-4.5")
                        .addUserMessage(prompt)
                        .tools(List.of(readTool))
                        .build()
        );

        if (response.choices().isEmpty()) {
            throw new RuntimeException("no choices in response");
        }

        // You can use print statements as follows for debugging, they'll be visible when running tests.
        System.err.println("Logs from your program will appear here!");

        Optional<List<ChatCompletionMessageToolCall>> OptTool = response.choices().get(0).message().toolCalls();
        if(OptTool.isPresent()){
            for(ChatCompletionMessageToolCall toolCall : OptTool.get()){
                String functionName = toolCall.function().name();
                switch (functionName){
                    case "Read":
                        ObjectMapper mapper = new ObjectMapper();
                        JsonNode toolCallArgs = mapper.readTree(toolCall.function().arguments());
                        String filename = toolCallArgs.findValue("parameter").textValue();
                        System.out.println(FileReadToolCall.readFile(filename));

                    default:
                        break;
                }
            }
        }else {
            // TODO: Uncomment the line below to pass the first stage
            System.out.print(response.choices().get(0).message().content().orElse(""));
        }
    }
}


