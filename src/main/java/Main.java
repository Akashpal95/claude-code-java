import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.core.JsonValue;
import com.openai.models.FunctionDefinition;
import com.openai.models.FunctionParameters;
import com.openai.models.chat.completions.*;

import java.io.IOException;
import java.util.*;

public class Main {
    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length < 2 || !"-p".equals(args[0])) {
            System.err.println("Usage: program -p <prompt>");
            System.exit(1);
        }

        String prompt = args[1];
//        String prompt = "This is a simple python project.\n" +
//                "- The starting point of this project is app/main.py.\n" +
//                "- The file app/expiry.py contains chemical properties";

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
                                .putAdditionalProperty("type", JsonValue.from("object"))
                                .putAdditionalProperty("properties", JsonValue.from(Map.of("file_path",
                                        Map.of("type",
                                                "string", "description",
                                                "The path to the file to read")
                                )))
                                .putAdditionalProperty("required", JsonValue.from(List.of("file_path")))
                                .build())
                        .build()
                ).build();

        ChatCompletionTool writeTool = ChatCompletionTool.builder()
                .type(JsonValue.from("function"))
                .function(FunctionDefinition.builder()
                        .name("Write")
                        .description("Write contents to a file and return success or failure")
                        .parameters(FunctionParameters.builder()
                                .putAdditionalProperty("type", JsonValue.from("object"))
                                .putAdditionalProperty("properties", JsonValue.from(Map.of("file_path",
                                        Map.of("type", "string", "description", "The path of the file to write to"), "content",
                                        JsonValue.from(Map.of("type", "string", "description","The content to write to the file")))))
                                .putAdditionalProperty("required", JsonValue.from(List.of("file_path", "content")))
                                .build()
                        ).build()

                ).build();

        ChatCompletionTool bashTool = ChatCompletionTool.builder()
                .type(JsonValue.from("function"))
                .function(FunctionDefinition.builder()
                        .name("Bash")
                        .description("Execute a shell command")
                        .parameters(
                                FunctionParameters.builder()
                                        .putAdditionalProperty("type", JsonValue.from("object"))
                                        .putAdditionalProperty("properties", JsonValue.from(Map.of("command",
                                                Map.of("type", "string", "description", "The command to execute"))))
                                        .putAdditionalProperty("required", JsonValue.from(List.of("command")))
                                        .build()
                        ).build()
        ).build();


        List<ChatCompletionMessageParam> messages = new ArrayList<>();
        messages.add(ChatCompletionMessageParam.ofUser(ChatCompletionUserMessageParam.builder().content(prompt).build()));

        int count = 0;
        while(true){
            count++;
            ChatCompletion response = client.chat().completions().create(
                    ChatCompletionCreateParams.builder()
                            .model("anthropic/claude-haiku-4.5")
                            .messages(messages)
                            .tools(List.of(readTool, writeTool, bashTool))
                            .build()
            );
            if (response.choices().isEmpty()) {
                throw new RuntimeException("no choices in response");
            }
            ChatCompletionAssistantMessageParam.Builder assistantMessageParamBuilder = ChatCompletionAssistantMessageParam
                    .builder();

            if(response.choices().get(0).message().content().isPresent()){
//                System.out.println(count + " response : " + response.choices().get(0).message().content().get());
                assistantMessageParamBuilder.content(response.choices().get(0).message().content().get());

            }

            if(response.choices().get(0).message().toolCalls().isPresent()){
                assistantMessageParamBuilder.toolCalls(response.choices().get(0).message().toolCalls().get());
            }

            messages.add(ChatCompletionMessageParam.ofAssistant(assistantMessageParamBuilder.build()));


            Optional<List<ChatCompletionMessageToolCall>> OptTool = response.choices().get(0).message().toolCalls();
            if(OptTool.isEmpty() || OptTool.get().isEmpty()) {
                System.out.print(response.choices().get(0).message().content().orElse(""));
                break;
            }
            for(ChatCompletionMessageToolCall toolCall : OptTool.get()) {
                String functionName = toolCall.function().name();
                if (functionName.equalsIgnoreCase("read")) {
                    ObjectMapper mapper = new ObjectMapper();
                    JsonNode toolCallArgs = mapper.readTree(toolCall.function().arguments());
//                    System.out.println("Tool call args : " + toolCallArgs);
                    String filename = toolCallArgs.findValue("file_path").textValue();
                    String toolCallResult = FileToolCall.readFile(filename);
//                    System.out.println("Tool call result : " + toolCallResult);
                    ChatCompletionToolMessageParam toolMsg = ChatCompletionToolMessageParam.builder()
                            .toolCallId(toolCall.id())
                            .content(toolCallResult)
                            .build();

                    messages.add(ChatCompletionMessageParam.ofTool(toolMsg));

                }else if(functionName.equalsIgnoreCase("write")){
                    ObjectMapper mapper = new ObjectMapper();
                    JsonNode toolCallArgs = mapper.readTree(toolCall.function().arguments());
//                    System.out.println("Tool call args : " + toolCallArgs);
                    String filename = toolCallArgs.findValue("file_path").textValue();
                    String content = toolCallArgs.findValue("content").textValue();
                    String toolCallResult = FileToolCall.writeFile(filename, content);
                    ChatCompletionToolMessageParam toolMsg = ChatCompletionToolMessageParam.builder()
                            .toolCallId(toolCall.id())
                            .content(toolCallResult)
                            .build();

                    messages.add(ChatCompletionMessageParam.ofTool(toolMsg));
                }else if(functionName.equalsIgnoreCase("bash")){
                    ObjectMapper mapper = new ObjectMapper();
                    JsonNode toolCallArgs = mapper.readTree(toolCall.function().arguments());
                    System.out.println("Tool call args : " + toolCallArgs);
                    String command = toolCallArgs.findValue("command").textValue();
                    String toolCallResult = BashToolCall.execBash(command);
                    ChatCompletionToolMessageParam toolMsg = ChatCompletionToolMessageParam.builder()
                            .toolCallId(toolCall.id())
                            .content(toolCallResult)
                            .build();
                    messages.add(ChatCompletionMessageParam.ofTool(toolMsg));
                }
            }
        }
    }
}


