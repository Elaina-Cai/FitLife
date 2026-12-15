package com.fitlife.util;

/**
 * 轻量 Markdown 清理工具：模型返回的内容常带有 # 标题、**加粗**、`代码`、- 列表等标记，
 * 在纯文本 TextArea 中直接展示会显得杂乱，这里统一转成易读的纯文本。
 */
public final class MarkdownUtil {

    private MarkdownUtil() {
    }

    // 把 Markdown 文本转换为适合 TextArea 展示的纯文本
    public static String renderForTextArea(String markdown) {
        if (markdown == null) {
            return "";
        }
        String text = markdown.replace("\r\n", "\n").replace("\r", "\n");

        // 去掉代码块围栏标记（保留代码内容）
        text = text.replaceAll("(?m)^\\s*```[a-zA-Z0-9_+\\-]*\\s*$", "");

        // 标题：去掉行首的 # 标记，保留标题文字
        text = text.replaceAll("(?m)^\\s{0,3}#{1,6}\\s*", "");

        // 分隔线
        text = text.replaceAll("(?m)^\\s*([-*_])\\s*\\1\\s*\\1[\\s\\-*_]*$", "────────────");

        // 列表符号：- / * 开头转为圆点
        text = text.replaceAll("(?m)^(\\s*)[-*+]\\s+", "$1• ");

        // 引用符号
        text = text.replaceAll("(?m)^(\\s*)>\\s?", "$1");

        // 去掉加粗、斜体、删除线、行内代码标记
        text = text.replace("**", "")
                .replace("__", "")
                .replace("~~", "")
                .replace("`", "");
        text = text.replaceAll("\\*([^*\\n]+)\\*", "$1");

        // 去掉多余空行（超过两个连续空行压缩为一个空行）
        text = text.replaceAll("\\n{3,}", "\n\n");

        return text.trim();
    }
}
