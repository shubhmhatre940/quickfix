package com.quickfix.tracking.application;

import com.quickfix.shared.config.QuickFixCorsProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final QuickFixCorsProperties corsProperties;
    private final TrackingWebSocketHandshakeInterceptor handshakeInterceptor;
    private final StompAuthorizationChannelInterceptor authorizationChannelInterceptor;

    public WebSocketConfig(
            QuickFixCorsProperties corsProperties,
            TrackingWebSocketHandshakeInterceptor handshakeInterceptor,
            StompAuthorizationChannelInterceptor authorizationChannelInterceptor) {
        this.corsProperties = corsProperties;
        this.handshakeInterceptor = handshakeInterceptor;
        this.authorizationChannelInterceptor = authorizationChannelInterceptor;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origins = corsProperties.allowedOrigins().toArray(new String[0]);
        registry.addEndpoint("/ws").setAllowedOrigins(origins).addInterceptors(handshakeInterceptor);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authorizationChannelInterceptor);
    }
}
