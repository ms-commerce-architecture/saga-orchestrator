package com.example.saga.messaging.event;

import com.example.saga.messaging.JsonPayloadCodec;
import com.example.saga.service.SagaOrchestratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SagaEventListener {

    private final JsonPayloadCodec codec;
    private final SagaOrchestratorService service;

    @KafkaListener(topics = "${app.topics.saga-events}")
    public void onMessage(@Payload String json,
                          @Header(KafkaHeaders.RECEIVED_KEY) String key) {
        SagaEvent event = codec.read(json, SagaEvent.class);
        log.debug("Received {} for saga {} (key={})", event.type(), event.sagaId(), key);
        service.handle(event);
    }
}
