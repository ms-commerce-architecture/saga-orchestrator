package com.example.saga.service;

import com.example.saga.domain.SagaInstance;

import com.example.saga.messaging.dto.StartSagaRequest;
import com.example.saga.messaging.event.SagaEvent;


public interface SagaOrchestratorService {
    public SagaInstance start(StartSagaRequest request  );
    public void handle(SagaEvent event);
}
