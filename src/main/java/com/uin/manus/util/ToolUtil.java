package com.uin.manus.util;

import com.uin.manus.tool.Tool;
import com.uin.manus.tool.ToolResult;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ToolUtil {

  /**
   * 执行工具请求并返回执行结果
   *
   * @param toolExecutionRequest 工具执行请求对象，包含工具名称和参数信息
   * @return ToolResult 工具执行结果，包含成功或错误信息
   */
  public static ToolResult runTool(ToolExecutionRequest toolExecutionRequest) {
    try {
      // 通过反射加载工具类并执行
      Class<?> aClass = Class.forName(toolExecutionRequest.name());
      Tool tool = (Tool) JsonUtil.toJsonObject(toolExecutionRequest.arguments(), aClass);
      assert tool != null;
      return tool.runTool();
    } catch (Exception e) {
      // 处理执行过程中的异常，返回错误结果
      return ToolResult.error(e.getMessage());
    }
  }

}
