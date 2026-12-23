package com.ramazan.keepup.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketYetkilendirici webSocketYetkilendirici;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Canlı grup sohbeti ve telemetri yayınları için /topic öneki
        config.enableSimpleBroker("/topic");
        // İstemcilerden sunucuya mesaj göndermek için /app öneki
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration kayit) {
        kayit.interceptors(webSocketYetkilendirici);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry kayit) {
        // WebSocket uç noktası: /ws. Yalnızca kendi sitemizden bağlanılabilir (varsayılan kural).
        kayit.addEndpoint("/ws").withSockJS();
        kayit.addEndpoint("/ws");
    }
}
