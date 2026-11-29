package io.github.everwynn.nova.ai.starter.web;

import io.github.everwynn.nova.ai.core.chat.ChatEngine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NovaAiChatControllerTest {

    private final ChatEngine engine = mock(ChatEngine.class);
    private final SseChatGateway gateway = mock(SseChatGateway.class);
    private final NovaAiChatController controller = new NovaAiChatController(engine, gateway);

    @Test
    void rejectsSendWhenClientIsNotConnected() {
        when(gateway.isOnline("c1")).thenReturn(false);
        ChatSendRequest request = new ChatSendRequest();
        request.setClientId("c1");
        request.setSessionId("s1");
        request.setMessage("hello");

        Result<String> result = controller.send(request);

        assertThat(result.getCode()).isEqualTo(1);
        assertThat(result.getMsg()).contains("未连接");
        verify(engine, never()).send(anyString(), anyString(), anyString());
    }
}
