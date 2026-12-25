package com.securevault.config;

import com.corundumstudio.socketio.Configuration;
import com.corundumstudio.socketio.SocketIOServer;
import com.securevault.service.ChatSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@org.springframework.context.annotation.Configuration
@ConditionalOnProperty(name = "securevault.socket-enabled", havingValue = "true", matchIfMissing = true)
public class SocketServerConfiguration {
    @Bean(initMethod = "start", destroyMethod = "stop")
    SocketIOServer socketIoServer(
            @Value("${securevault.socket-port:5001}") int port,
            @Value("${securevault.frontend-url}") String frontendUrl,
            ChatSocketHandler handler) {
        Configuration configuration = new Configuration();
        configuration.setHostname("0.0.0.0");
        configuration.setPort(port);
        configuration.setOrigin(frontendUrl);
        configuration.setEnableCors(true);
        SocketIOServer server = new SocketIOServer(configuration);
        handler.register(server);
        return server;
    }
}
