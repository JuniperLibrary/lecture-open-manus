package com.uin.manus.agent;

import com.uin.manus.tool.Tool;
import com.uin.manus.tool.ToolResult;
import com.uin.manus.util.ToolUtil;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.util.List;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

@EqualsAndHashCode(callSuper = true)
@Slf4j
@Data
@Builder
public class ToolCallAgent extends ReActAgent {

  private ChatMemory memory;

  private ChatLanguageModel languageModel;

  private String prompt;

  private static final String SYSTEM_PROMPT = """
      你是一个全能的 AI 助手，可以解决用户提出的任何任务。你可以调用各种工具来完成各种复杂的请求。
      你可以进行编程，浏览网页，进行网页信息检索，进行处理等等。
      """;

  private static final String STEP_PROMPT = """
      你可以使用以下工具与计算机交互：
      - com.uin.manus.tool.PythonTool：执行 Python 代码，与计算机系统交互，进行数据处理
      - com.uin.manus.tool.FileSaverTool：本地保存文件，例如 txt、py、html 等
      - com.uin.manus.tool.SearchTool：执行网页信息检索
      - com.uin.manus.tool.PythonPackageInstaller ：python安装包工具，可以安装python需要的依赖包
      - com.uin.manus.tool.BrowserUseTool: 一个浏览器自动化操作的智能体，可以完成所有与浏览器的交互，并返回结果
      - com.uin.manus.tool.TerminateTool：使用此工具可以表明已完成请求
      根据用户需求，主动选择最合适的工具或工具组合。对于复杂任务，可以将问题拆解，并逐步使用不同工具来解决。在使用每个工具后，清楚地解释执行结果，并建议下一步行动
      """;

  private List<ToolExecutionRequest> requests;

  @Override
  public boolean think() {
    // 判断当前步骤是否为第一步
    if (getCurrentStep() == 1) {
      // 如果是第一步，添加系统提示信息和用户输入提示信息到聊天记忆中
      getMemory().add(SystemMessage.systemMessage(SYSTEM_PROMPT));
      getMemory().add(UserMessage.from(getPrompt() + "," + STEP_PROMPT));
    } else {
      // 如果不是第一步，只添加步骤提示信息到聊天记忆中
      getMemory().add(UserMessage.from(STEP_PROMPT));
    }
    // 调用语言模型进行聊天，获取响应
    ChatResponse chatResponse = getLanguageModel().doChat(ChatRequest.builder()
        .messages(getMemory().messages()) // 获取聊天记忆中的消息
        .parameters(ChatRequestParameters.builder()
            .toolSpecifications(
                getTools().stream().map(Tool::getToolSpecification).toList()) // 获取工具规范列表
            .build())
        .build());

    // 如果AI消息中有文本内容，则记录日志
    if (StringUtils.isNotBlank(chatResponse.aiMessage().text())) {
      log.info("AI开始思考：{}", chatResponse.aiMessage().text());
    }
    // 如果AI消息中有工具执行请求，则记录日志并保存请求列表
    if (chatResponse.aiMessage().hasToolExecutionRequests()) {
      requests = chatResponse.aiMessage().toolExecutionRequests();
      log.info("准备调用工具，选择了{}个工具准备执行",
          chatResponse.aiMessage().toolExecutionRequests().size());

    }
    // 返回是否有工具执行请求
    return chatResponse.aiMessage().hasToolExecutionRequests();
  }

  /**
   * 执行工具操作的方法
   * <p>
   * 该方法会遍历所有的工具执行请求，依次执行每个工具，并将执行结果记录到内存中
   * </p>
   *
   * @return ToolResult 最后一个执行的工具的结果
   */
  @Override
  public ToolResult action() {
    ToolResult toolResult = null;

    // 遍历所有工具执行请求并依次执行
    for (ToolExecutionRequest toolExecutionRequest : requests) {
      log.info("工具：{} 准备执行", toolExecutionRequest.name());
      toolResult = ToolUtil.runTool(toolExecutionRequest);

      // 格式化执行结果并添加到内存中
      String result = "Observed output of cmd '%s' , executed : %s ".formatted(
          toolExecutionRequest.name(),
          toolResult.getResult());
      getMemory().add(AiMessage.aiMessage(result));
    }

    return toolResult;
  }
}
