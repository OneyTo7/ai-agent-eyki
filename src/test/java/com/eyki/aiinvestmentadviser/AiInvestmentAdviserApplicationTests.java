package com.eyki.aiinvestmentadviser;

import com.eyki.aiinvestmentadviser.app.AiLoveAgent;
import com.eyki.aiinvestmentadviser.dto.TextReportDto;
import jakarta.annotation.Resource;
import java.util.UUID;
import net.minidev.json.JSONValue;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.util.Assert;

@SpringBootTest
class AiInvestmentAdviserApplicationTests {

    @Resource
    private AiLoveAgent aiLoveAgent;

    @Test
    public void testDoChat() {
        String conversationId = UUID.randomUUID().toString();
        //第一个问题
        String response = aiLoveAgent.doChat("你好,你能做什么？", conversationId);
        System.out.println(response);
        //第二个问题
        response = aiLoveAgent.doChat("我想快速地找到一位女朋友，有什么好方法吗？", conversationId);
        System.out.println(response);
        //第三个问题
        response = aiLoveAgent.doChat("我应该接受相亲吗？", conversationId);
        System.out.println(response);
        //第四个问题 String response = aiLoveAgent.doChat("之前我们说了哪些内容？", conversationId);
        System.out.println(response);

    }

    @Test
    void doChatWithReport() {
        String conversationId = UUID.randomUUID().toString();
        TextReportDto textReportDto =
            aiLoveAgent.doChatWithReport("你好,三年的女朋友我该怎么提出结婚申请", conversationId);
        System.out.println(JSONValue.toJSONString(textReportDto));
        Assert.notNull(textReportDto, "report is null");
    }

    @Test
    void doChatWithRag() {
        //        String conversationId = UUID.randomUUID().toString();
        //        String response = aiLoveAgent.doChatWithRag("谁是狗？", conversationId);
        //        System.out.println(response);

        String conversationId = UUID.randomUUID().toString();
        String response = aiLoveAgent.doChatWithRag("婚后我该怎么做增加关系亲密度？", conversationId);
        System.out.println(response);
    }
}
