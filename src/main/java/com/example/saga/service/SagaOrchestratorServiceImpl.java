package com.example.saga.service;

import com.example.saga.Exception.SagaAlreadyExistsException;
import com.example.saga.domain.Enum.SagaStatus;
import com.example.saga.domain.Enum.SagaStep;
import com.example.saga.domain.ProcessedMessage;
import com.example.saga.domain.SagaInstance;

import com.example.saga.domain.SagaOutbox;
import com.example.saga.mapper.SagaCommandMapper;
import com.example.saga.messaging.JsonPayloadCodec;
import com.example.saga.messaging.command.CommandType;
import com.example.saga.messaging.dto.StartSagaRequest;
import com.example.saga.messaging.event.SagaEvent;
import com.example.saga.messaging.event.SagaEventType;
import com.example.saga.repository.ProcessedMessageRepository;
import com.example.saga.repository.SagaInstanceRepository;
import com.example.saga.repository.SagaOutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;


@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public  class SagaOrchestratorServiceImpl implements SagaOrchestratorService{


    private static final String STOCK_RESERVATION_FAILED_REASON="Stock reservation failed";
    private static final  String PAYMENT_FAILED_REASON="Payment failed";
    private static final String COMPENSATED_REASON= "Payment failed; inventory reservation released";
    private static final String ORDER_CONFIRMATION_FAILED_REASON = "Order confirmation failed; payment refunded";

    private final ProcessedMessageRepository processed;
    private final SagaInstanceRepository sagas;
    private final SagaOutboxRepository outbox;
    private final SagaCommandMapper commands;
    private final JsonPayloadCodec  codec;


    @Transactional
    @Override
    public SagaInstance start(StartSagaRequest request) {

        if (sagas.findByOrderNumber(request.orderNumber()).isPresent()) {
            throw new SagaAlreadyExistsException(request.orderNumber());
        }

        SagaInstance saga = new SagaInstance(
                UUID.randomUUID().toString(), request.orderNumber(), codec.write(request));
        saga.transitionTo(SagaStatus.WAITING_FOR_STOCK, SagaStep.RESERVE_STOCK.name());
        sagas.save(saga);
        emit(saga,CommandType.RESERVE_STOCK,commands.reserveStock(saga,request));
      return saga;
    }

    @Override
    public void handle(SagaEvent event) {
        validate(event);
        SagaEventType type = SagaEventType.fromWireName(event.type());
        if (processed.existsById(event.eventId())){
            log.debug("Duplicate event{} ignored", event.eventId());
            return;
        }
        Optional<SagaInstance> saga = sagas.findById(event.sagaId());
        if (saga.isEmpty()) {
            log.warn("Ignoring event {} for unknown saga {}", event.eventId(), event.sagaId());
            processed.save(new ProcessedMessage(event.eventId()));
            return;
        }

        dispatch(type, saga.get(), event);

        processed.save(new ProcessedMessage(event.eventId()));

    }

    private void dispatch(SagaEventType type , SagaInstance saga ,SagaEvent event){
        switch (type){
            case STOCK_RESERVED ->  onStockReserved(saga);
            case STOCK_RESERVATION_FAILED -> onStockReservationFailed(saga,event);
            case PAYMENT_COMPLETED -> onPaymentCompleted(saga);
            case PAYMENT_FAILED -> onPaymentFailed(saga,event);
            case STOCK_RELEASED -> onStockReleased(saga);
            case STOCK_RELEASE_FAILED -> onStockReleaseFailed(saga);
            case ORDER_CONFIRMED -> onOrderConfirmed(saga);
            case ORDER_CONFIRMATION_FAILED -> onOrderConfirmationFailed(saga, event);
            case PAYMENT_REFUNDED -> onPaymentRefunded(saga);
            case PAYMENT_REFUND_FAILED -> onPaymentRefundFailed(saga, event);
        }
    }

    private void onStockReserved(SagaInstance saga){
        if (isIn(saga, SagaStatus.WAITING_FOR_STOCK)) {
            return;
        }

        StartSagaRequest request= codec.read(saga.getRequestPayload(), StartSagaRequest.class);
        saga.transitionTo(SagaStatus.WAITING_FOR_PAYMENT,SagaStep.PROCESS_PAYMENT.name());
        emit(saga,CommandType.PROCESS_PAYMENT,commands.processPayment(saga,request));
    }


    private void onStockReservationFailed(SagaInstance saga,SagaEvent event){
        if (isIn(saga, SagaStatus.WAITING_FOR_STOCK)) {
            return;
        }
        saga.fail(reasonOrDefault(event,STOCK_RESERVATION_FAILED_REASON));
        emit(saga,CommandType.REJECT_ORDER,commands.rejectOrder(saga));
    }

    private void onPaymentCompleted(SagaInstance saga){
        if (isIn(saga, SagaStatus.WAITING_FOR_PAYMENT)){
            return;
        }
        saga.transitionTo(SagaStatus.WAITING_FOR_ORDER_CONFIRMATION,SagaStep.CONFIRM_ORDER.name());
        emit(saga,CommandType.CONFIRM_ORDER,commands.confirmOrder(saga));
    }


    private void onPaymentFailed(SagaInstance saga, SagaEvent event){
        if (isIn(saga, SagaStatus.WAITING_FOR_PAYMENT)){
            return;
        }
        saga.transitionTo(SagaStatus.COMPENSATING, SagaStep.RESERVE_STOCK.name());
        emit(saga,CommandType.RELEASE_STOCK,commands.releaseStock(saga,reasonOrDefault(event,PAYMENT_FAILED_REASON)));
    }

    private void onStockReleased(SagaInstance saga){
        if (isIn(saga, SagaStatus.COMPENSATING)){
            return;
        }
        saga.fail(COMPENSATED_REASON);
        emit(saga,CommandType.REJECT_ORDER,commands.rejectOrder( saga));
    }

    private void onStockReleaseFailed(SagaInstance saga) {
        if (isIn(saga, SagaStatus.COMPENSATING)) {
            return;
        }

        log.warn("Stock release failed for saga {} (order {}); manual retry required",
                saga.getSagaId(), saga.getOrderNumber());
        saga.transitionTo(SagaStatus.COMPENSATING, SagaStep.RETRY_RELEASE_STOCK.name());
        emit(saga, CommandType.RELEASE_STOCK, commands.releaseStock(saga, "Retry stock release"));
    }

    private void onOrderConfirmed(SagaInstance saga) {
        if (isIn(saga, SagaStatus.WAITING_FOR_ORDER_CONFIRMATION)) {
            return;
        }
        saga.transitionTo(SagaStatus.COMPLETED, SagaStep.COMPLETED.name());
    }

    private void onOrderConfirmationFailed(SagaInstance saga, SagaEvent event) {
        if (isIn(saga, SagaStatus.WAITING_FOR_ORDER_CONFIRMATION)) {
            return;
        }

        saga.transitionTo(SagaStatus.COMPENSATING, SagaStep.REFUND_PAYMENT.name());
        StartSagaRequest request = codec.read(saga.getRequestPayload(), StartSagaRequest.class);
        emit(saga, CommandType.REFUND_OR_VOID_PAYMENT,
                commands.refundOrVoidPayment(saga, request, reasonOrDefault(event, "Order confirmation failed")));
    }

    private void onPaymentRefunded(SagaInstance saga) {
        if (isIn(saga, SagaStatus.COMPENSATING) ||
                !(SagaStep.REFUND_PAYMENT.name().equals(saga.getCurrentStep()) ||
                  SagaStep.RETRY_REFUND_PAYMENT.name().equals(saga.getCurrentStep()))) {
            return;
        }
        saga.fail(ORDER_CONFIRMATION_FAILED_REASON);
        emit(saga, CommandType.REJECT_ORDER, commands.rejectOrder(saga));
    }

    private void onPaymentRefundFailed(SagaInstance saga, SagaEvent event) {
        if (isIn(saga, SagaStatus.COMPENSATING)) {
            return;
        }
        log.warn("Payment refund failed for saga {} (order {}); scheduling durable retry",
                saga.getSagaId(), saga.getOrderNumber());
        saga.transitionTo(SagaStatus.COMPENSATING, SagaStep.RETRY_REFUND_PAYMENT.name());
        StartSagaRequest request = codec.read(saga.getRequestPayload(), StartSagaRequest.class);
        emit(saga, CommandType.REFUND_OR_VOID_PAYMENT,
                commands.refundOrVoidPayment(saga, request, reasonOrDefault(event, "Retry payment refund")));
    }

    private boolean isIn(SagaInstance saga, SagaStatus expected){
        if (saga.getStatus() == expected ){
            return false;
        }
        log.debug("Ignoring event for saga {}: status is {}, expected {}",
                saga.getSagaId(), saga.getStatus(), expected);
        return true;
    }

    private static  String reasonOrDefault(SagaEvent event,String defaultReason){
        return event.reason() ==null ? defaultReason : event.reason();
    }

    private static  void validate(SagaEvent event){
        if (event == null || isBlank(event.eventId()) || isBlank(event.sagaId()) || isBlank(event.type())) {
            throw new IllegalArgumentException("eventId, sagaId and type must be non-blank");
        }
        SagaEventType.fromWireName(event.type());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();

    }


    private void emit(SagaInstance saga, CommandType type, Object payload) {
        String topic = switch (type) {
            case RESERVE_STOCK, RELEASE_STOCK -> "inventory-commands";
            case PROCESS_PAYMENT, REFUND_OR_VOID_PAYMENT -> "payment-commands";
            case CONFIRM_ORDER, REJECT_ORDER -> "order-commands";
        };

        outbox.save(new SagaOutbox(
                topic,
                saga.getSagaId(),
                type.getWireName(),
                codec.write(payload)
        ));
    }

}
