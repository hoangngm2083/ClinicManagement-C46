package com.clinic.c46.CommonService.config;

import com.fasterxml.jackson.databind.ObjectMapper;




import org.axonframework.serialization.Serializer;
import org.axonframework.serialization.json.JacksonSerializer;



import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.PropertySource;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@PropertySource("classpath:application-common.properties")
@EnableScheduling
public class CommonAxonConfig {
    @Bean
    @Primary
    public Serializer serializer(ObjectMapper objectMapper) {
        // Tạo một bản copy của ObjectMapper để cấu hình độc lập
        ObjectMapper copyObjectMapper = objectMapper.copy();

        // **QUAN TRỌNG:** Thêm Default Typing để Jackson thêm trường "@class"
        // vào JSON/Payload cho các đối tượng và List.
        // Điều này giúp Axon biết kiểu Generic thực sự của các phần tử trong List.
        return JacksonSerializer.builder()
                .objectMapper(copyObjectMapper)
                .defaultTyping()
                .lenientDeserialization()
                .build();
    }

    // DeadlineManager -> DeadlineManagerConfig; error handler + DLQ -> EventProcessorErrorHandlingConfig.
}
