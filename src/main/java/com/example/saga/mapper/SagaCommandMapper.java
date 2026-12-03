package com.example.saga.mapper;


import com.example.saga.domain.SagaInstance;
import com.example.saga.messaging.command.*;
import com.example.saga.messaging.dto.StartSagaRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.UUID;

@Mapper(componentModel = "spring" , imports = UUID.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SagaCommandMapper {

    @Mapping(target = "commandId",expression = "java(UUID.randomUUID().toString())")
    @Mapping(target = "sagaId",source = "saga.sagaId")
    @Mapping(target = "orderNumber", source = "saga.orderNumber")
    @Mapping(target = "items",source = "request.items")
    ReserveStockCommand reserveStock(SagaInstance saga, StartSagaRequest request);

    @Mapping(target = "commandId" , expression = "java(UUID.randomUUID().toString())")
    @Mapping(target = "sagaId" , source = "saga.sagaId")
    @Mapping(target = "orderNumber", source = "saga.orderNumber")
    @Mapping(target = "customerId",source = "request.customerId")
    @Mapping(target = "amount", source = "request.amount")
    @Mapping(target = "currency" ,source = "request.currency")
    @Mapping(target = "idempotencyKey" , source = "saga.sagaId")
    ProcessPaymentCommand processPayment(SagaInstance saga , StartSagaRequest request);

    @Mapping(target = "commandId", expression = "java(UUID.randomUUID().toString())")
    @Mapping(target = "sagaId", source = "saga.sagaId")
    @Mapping(target = "orderNumber", source = "saga.orderNumber")
    @Mapping(target = "customerId", source = "request.customerId")
    @Mapping(target = "amount", source = "request.amount")
    @Mapping(target = "reason", source = "reason")
    RefundOrVoidPaymentCommand refundOrVoidPayment(SagaInstance saga, StartSagaRequest request, String reason);

    @Mapping(target = "commandId" ,expression = "java(UUID.randomUUID().toString())")
    @Mapping(target = "sagaId" , source = "saga.sagaId")
    @Mapping(target = "orderNumber",source = "saga.orderNumber")
    @Mapping(target = "reason", source = "reason")
    ReleasesStockCommand releaseStock(SagaInstance saga , String reason);

    @Mapping(target = "commandId",expression = "java(UUID.randomUUID().toString())")
    ConfirmOrderCommand confirmOrder(SagaInstance saga);

    @Mapping(target = "sagaId", source = "saga.sagaId")
    @Mapping(target = "orderNumber", source = "saga.orderNumber")
    @Mapping(target = "reason", source = "saga.failureReason")
    RejectOrderCommand rejectOrder(SagaInstance saga);
}
